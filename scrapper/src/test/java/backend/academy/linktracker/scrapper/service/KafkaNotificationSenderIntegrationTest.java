package backend.academy.linktracker.scrapper.service;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.scrapper.TestcontainersConfiguration;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Интеграционный тест: {@link KafkaNotificationSender} реально отправляет сообщение в Kafka.
 *
 * <p>Поднимает полный Spring-контекст + Kafka (Testcontainers).
 * Создаёт raw KafkaConsumer для верификации содержимого топика.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = "app.notification-transport=KAFKA")
public class KafkaNotificationSenderIntegrationTest {

    @Autowired
    NotificationSender notificationSender;

    @Autowired
    KafkaProperties kafkaProperties;

    private KafkaConsumer<String, String> testConsumer;
    private final JsonMapper jsonMapper = new JsonMapper();

    private static final String TOPIC = "link-updates";
    private static final String URL = "https://github.com/user/repo";

    /**
     * Динамически подставляет bootstrap-servers из Kafka Testcontainer.
     *
     * <p>{@code @DynamicPropertySource} выполняется ПОСЛЕ загрузки yaml-файлов,
     * поэтому гарантированно перекрывает {@code spring.kafka.bootstrap-servers}
     * из application.yaml.
     */
    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", TestcontainersConfiguration.KAFKA::getBootstrapServers);
    }

    @BeforeEach
    void setUpConsumer() {
        // Создаём независимый консьюмер для проверки содержимого топика
        testConsumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                String.join(",", kafkaProperties.getBootstrapServers()),
                ConsumerConfig.GROUP_ID_CONFIG,
                "test-verification-group",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,
                "true",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class));
        testConsumer.subscribe(List.of(TOPIC));
    }

    @AfterEach
    void tearDown() {
        testConsumer.close();
    }

    @Test
    void sendUpdate_messageAppearsInKafkaTopic() {
        LinkUpdate update = LinkUpdate.builder()
                .id(1L)
                .url(URL)
                .description("New commit pushed")
                .tgChatIds(List.of(100L, 200L))
                .build();

        notificationSender.sendUpdate(update);

        // Поллим топик до 10 секунд
        ConsumerRecords<String, String> records = ConsumerRecords.empty();
        long deadline = System.currentTimeMillis() + 10_000;
        while (records.isEmpty() && System.currentTimeMillis() < deadline) {
            records = testConsumer.poll(Duration.ofMillis(500));
        }

        assertThat(records.count()).isGreaterThanOrEqualTo(1);

        ConsumerRecord<String, String> record = records.iterator().next();

        // Ключ = URL
        assertThat(record.key()).isEqualTo(URL);
        // Значение — JSON с корректными данными
        LinkUpdate deserialized = jsonMapper.readValue(record.value(), LinkUpdate.class);
        assertThat(deserialized.url()).isEqualTo(URL);
        assertThat(deserialized.description()).isEqualTo("New commit pushed");
        assertThat(deserialized.tgChatIds()).containsExactlyInAnyOrder(100L, 200L);
    }
}
