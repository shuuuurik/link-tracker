package backend.academy.linktracker.bot.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import backend.academy.linktracker.bot.TestcontainersConfiguration;
import backend.academy.linktracker.bot.dto.LinkUpdate;
import backend.academy.linktracker.bot.telegram.TelegramUpdateHandler;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockReset;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.wiremock.spring.EnableWireMock;
import tools.jackson.databind.json.JsonMapper;

/**
 * Интеграционные тесты Kafka-консьюмера {@link LinkUpdateConsumer} в Bot-сервисе.
 *
 * <p>Поднимает реальный Kafka (Testcontainers), мокирует TelegramUpdateHandler.
 * Отправляет сообщение через тестовый продьюсер и проверяет, что консьюмер его обработал.
 *
 * <p>DLQ-консьюмер создаётся в {@code @BeforeEach} с уникальным {@code group.id}
 * для каждого теста — это гарантирует, что каждый тест читает DLQ с нуля
 * и не видит сообщения от предыдущих тестов.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@EnableWireMock
public class LinkUpdateConsumerTest {

    @MockitoBean(reset = MockReset.BEFORE)
    TelegramUpdateHandler telegramUpdateHandler;

    @Autowired
    KafkaProperties kafkaProperties;

    private KafkaTemplate<String, String> testProducer;
    private KafkaConsumer<String, String> dlqConsumer;
    private final JsonMapper jsonMapper = new JsonMapper();

    private static final String TOPIC = "link-updates";
    private static final String DLQ_TOPIC = "link-updates-dlq";
    private static final String URL = "https://github.com/user/repo";

    /** Динамически подставляет bootstrap-servers из Kafka Testcontainer. */
    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", TestcontainersConfiguration.KAFKA::getBootstrapServers);
    }

    @BeforeEach
    void setUp() {
        String bootstrapServers = String.join(",", kafkaProperties.getBootstrapServers());

        // Создаём отдельный продьюсер для тестов, чтобы не зависеть от бинов Scrapper
        testProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class)));

        // DLQ-консьюмер с фиксированным group.id — читает с начала при первом запуске,
        // далее продолжает с последнего оффсета
        dlqConsumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                bootstrapServers,
                ConsumerConfig.GROUP_ID_CONFIG,
                "dlq-test-consumer",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,
                "true",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class));
        dlqConsumer.subscribe(List.of(DLQ_TOPIC));

        drainDlq();
    }

    @AfterEach
    void tearDown() {
        dlqConsumer.close();
    }

    /**
     * Вычитывает все сообщения из DLQ, которые уже там есть.
     * После вызова следующий poll вернёт только новые сообщения.
     */
    private void drainDlq() {
        // Поллим несколько раз, чтобы гарантированно вычитать всё
        long deadline = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < deadline) {
            var records = dlqConsumer.poll(Duration.ofMillis(500));
            if (records.isEmpty()) {
                break;
            }
        }
    }

    /**
     * Поллит DLQ до появления ожидаемого количества НОВЫХ сообщений.
     * Возвращает список новых записей.
     */
    private List<ConsumerRecord<String, String>> pollNewDlqRecords(int expectedCount, Duration timeout) {
        List<ConsumerRecord<String, String>> result = new ArrayList<>();
        long deadline = System.currentTimeMillis() + timeout.toMillis();

        while (result.size() < expectedCount && System.currentTimeMillis() < deadline) {
            var records = dlqConsumer.poll(Duration.ofMillis(500));
            records.forEach(result::add);
        }
        return result;
    }

    /**
     * Проверяет, что за указанное время в DLQ НЕ появилось новых сообщений.
     */
    private void assertNoDlqMessages(Duration waitTime) {
        var records = pollNewDlqRecords(1, waitTime);
        assertThat(records).isEmpty();
    }

    @Test
    void validMessage_isProcessedSuccessfully() throws Exception {
        LinkUpdate update = LinkUpdate.builder()
                .id(1L)
                .url(URL)
                .description("New issue opened")
                .tgChatIds(List.of(42L))
                .build();

        testProducer.send(TOPIC, URL, jsonMapper.writeValueAsString(update)).get();

        // Ждём пока консьюмер обработает сообщение (до 10 секунд)
        await().atMost(10, TimeUnit.SECONDS)
                .untilAsserted(() -> verify(telegramUpdateHandler).sendLinkUpdate(any(LinkUpdate.class)));
    }

    @Test
    void validMessage_correctDataPassedToHandler() throws Exception {
        LinkUpdate update = LinkUpdate.builder()
                .id(99L)
                .url(URL)
                .description("PR merged")
                .tgChatIds(List.of(100L, 200L))
                .build();

        testProducer.send(TOPIC, URL, jsonMapper.writeValueAsString(update)).get();

        // Ждём и захватываем аргумент
        ArgumentCaptor<LinkUpdate> captor = ArgumentCaptor.forClass(LinkUpdate.class);
        await().atMost(10, TimeUnit.SECONDS)
                .untilAsserted(() -> verify(telegramUpdateHandler).sendLinkUpdate(captor.capture()));

        LinkUpdate received = captor.getValue();
        assertThat(received.url()).isEqualTo(URL);
        assertThat(received.description()).isEqualTo("PR merged");
        assertThat(received.tgChatIds()).containsExactlyInAnyOrder(100L, 200L);
    }

    @Test
    void invalidJson_isNotProcessed_andSentToDlq() throws Exception {
        String invalidJson = "{ not valid json !!!";
        testProducer.send(TOPIC, URL, invalidJson).get();

        // Хендлер НЕ был вызван
        await().during(3, TimeUnit.SECONDS)
                .atMost(5, TimeUnit.SECONDS)
                .untilAsserted(() -> verify(telegramUpdateHandler, never()).sendLinkUpdate(any()));

        // Сообщение попало в DLQ
        List<ConsumerRecord<String, String>> dlqRecords = pollNewDlqRecords(1, Duration.ofSeconds(10));
        assertThat(dlqRecords).hasSize(1);
        assertThat(dlqRecords.getFirst().value()).isEqualTo(invalidJson);
    }

    @Test
    void emptyMessage_isNotProcessed() throws Exception {
        testProducer.send(TOPIC, URL, "").get();

        await().during(3, TimeUnit.SECONDS)
                .atMost(5, TimeUnit.SECONDS)
                .untilAsserted(() -> verify(telegramUpdateHandler, never()).sendLinkUpdate(any()));

        List<ConsumerRecord<String, String>> dlqRecords = pollNewDlqRecords(1, Duration.ofSeconds(10));
        assertThat(dlqRecords).hasSize(1);
    }

    @Test
    void messageWithNullUrl_failsValidation_notProcessed() throws Exception {
        // Формируем JSON с пустым URL — пройдёт десериализацию, но упадёт на валидации
        String json = "{\"id\":1,\"url\":\"\",\"tgChatIds\":[42]}";
        testProducer.send(TOPIC, URL, json).get();

        await().during(3, TimeUnit.SECONDS)
                .atMost(5, TimeUnit.SECONDS)
                .untilAsserted(() -> verify(telegramUpdateHandler, never()).sendLinkUpdate(any()));

        List<ConsumerRecord<String, String>> dlqRecords = pollNewDlqRecords(1, Duration.ofSeconds(10));
        assertThat(dlqRecords).hasSize(1);
    }

    @Test
    void messageWithEmptyChatIds_failsValidation_notProcessed() throws Exception {
        String json = "{\"id\":1,\"url\":\"https://github.com/x/y\",\"tgChatIds\":[]}";
        testProducer.send(TOPIC, URL, json).get();

        await().during(3, TimeUnit.SECONDS)
                .atMost(5, TimeUnit.SECONDS)
                .untilAsserted(() -> verify(telegramUpdateHandler, never()).sendLinkUpdate(any()));

        List<ConsumerRecord<String, String>> dlqRecords = pollNewDlqRecords(1, Duration.ofSeconds(10));
        assertThat(dlqRecords).hasSize(1);
    }

    @Test
    void businessError_retriedNTimes_thenSentToDlq() throws Exception {
        // TelegramUpdateHandler всегда бросает исключение — имитируем бизнес-ошибку
        AtomicInteger callCount = new AtomicInteger(0);
        doAnswer(_ -> {
                    callCount.incrementAndGet();
                    throw new RuntimeException("Telegram API temporarily unavailable");
                })
                .when(telegramUpdateHandler)
                .sendLinkUpdate(any());

        LinkUpdate update = LinkUpdate.builder()
                .id(1L)
                .url(URL)
                .description("test")
                .tgChatIds(List.of(42L))
                .build();
        testProducer.send(TOPIC, URL, jsonMapper.writeValueAsString(update)).get();

        // retry-attempts=2 в application-test.yaml -> Spring Kafka сделает 1 + 2 = 3 вызова
        int expectedAttempts = 3; // 1 попытка + 2 ретрая

        await().atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(callCount.get()).isEqualTo(expectedAttempts));

        // Сообщение попало в DLQ после исчерпания попыток
        List<ConsumerRecord<String, String>> dlqRecords = pollNewDlqRecords(1, Duration.ofSeconds(10));
        assertThat(dlqRecords).hasSize(1);

        // После исчерпания попыток — хендлер не вызывается больше (сообщение ушло в DLQ)
        int finalCount = callCount.get();
        Thread.sleep(500); // небольшая пауза
        assertThat(callCount.get()).isEqualTo(finalCount);
    }

    @Test
    void businessError_firstAttemptFails_secondSucceeds() throws Exception {
        // Первый вызов падает, второй успешен — сообщение обработано
        var callCount = new AtomicInteger(0);
        doAnswer(_ -> {
                    if (callCount.incrementAndGet() == 1) {
                        throw new RuntimeException("Transient error");
                    }
                    return null;
                })
                .when(telegramUpdateHandler)
                .sendLinkUpdate(any());

        LinkUpdate update =
                LinkUpdate.builder().id(1L).url(URL).tgChatIds(List.of(42L)).build();
        testProducer.send(TOPIC, URL, jsonMapper.writeValueAsString(update)).get();

        // Ждём успешной обработки — именно 2 вызова (1 ошибка + 1 успех)
        await().atMost(15, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(callCount.get()).isEqualTo(2));

        // В DLQ ничего НЕ попало — сообщение обработано успешно со второй попытки
        assertNoDlqMessages(Duration.ofSeconds(3));
    }
}
