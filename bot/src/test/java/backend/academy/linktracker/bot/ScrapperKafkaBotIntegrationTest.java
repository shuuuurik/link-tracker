package backend.academy.linktracker.bot;

import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

import backend.academy.linktracker.bot.dto.LinkUpdate;
import backend.academy.linktracker.bot.telegram.TelegramUpdateHandler;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
 * Интеграционный тест полного пути: "Scrapper" -> Kafka -> Bot -> TelegramUpdateHandler.
 *
 * <p>Имитируем роль Scrapper: напрямую пишем в Kafka-топик через тестовый продьюсер.
 * Bot поднимается как реальный Spring-контекст и читает из того же топика.
 * TelegramUpdateHandler замокирован — проверяем что он был вызван с правильными данными.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@EnableWireMock
public class ScrapperKafkaBotIntegrationTest {

    @MockitoBean(reset = MockReset.BEFORE)
    TelegramUpdateHandler telegramUpdateHandler;

    @Autowired
    KafkaProperties kafkaProperties;

    private KafkaTemplate<String, String> scrapperSimulator;
    private final JsonMapper jsonMapper = new JsonMapper();

    private static final String TOPIC = "link-updates";

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", TestcontainersConfiguration.KAFKA::getBootstrapServers);
    }

    @BeforeEach
    void setUp() {
        // Создаём продьюсер, симулирующий Scrapper
        scrapperSimulator = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                String.join(",", kafkaProperties.getBootstrapServers()),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class)));
    }

    @Test
    void scrapperSendsToKafka_botReceivesAndNotifiesUser() throws Exception {
        // Scrapper обнаружил обновление и отправил в Kafka
        LinkUpdate update = LinkUpdate.builder()
                .id(42L)
                .url("https://github.com/spring-projects/spring-boot")
                .description("New release: Spring Boot 4.1.0")
                .tgChatIds(List.of(111L, 222L))
                .build();
        String json = jsonMapper.writeValueAsString(update);

        // Scrapper публикует в Kafka (ключ = URL для партиционирования)
        scrapperSimulator.send(TOPIC, update.url(), json).get();

        // Bot прочитал из Kafka и вызвал TelegramUpdateHandler
        await().atMost(15, TimeUnit.SECONDS)
                .pollInterval(500, TimeUnit.MILLISECONDS)
                .untilAsserted(() -> verify(telegramUpdateHandler).sendLinkUpdate(any(LinkUpdate.class)));
    }

    @Test
    void multipleUpdates_allDeliveredToBot() throws Exception {
        // Scrapper отправляет несколько уведомлений
        for (int i = 1; i <= 3; i++) {
            LinkUpdate update = LinkUpdate.builder()
                    .id((long) i)
                    .url("https://github.com/user/repo-" + i)
                    .tgChatIds(List.of((long) (i * 10)))
                    .build();
            scrapperSimulator
                    .send(TOPIC, update.url(), jsonMapper.writeValueAsString(update))
                    .get();
        }

        // Все 3 должны быть доставлены
        await().atMost(20, TimeUnit.SECONDS)
                .untilAsserted(() -> verify(telegramUpdateHandler, org.mockito.Mockito.times(3))
                        .sendLinkUpdate(any(LinkUpdate.class)));
    }
}
