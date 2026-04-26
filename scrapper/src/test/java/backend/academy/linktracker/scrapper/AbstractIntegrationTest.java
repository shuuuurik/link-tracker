package backend.academy.linktracker.scrapper;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Базовый класс для интеграционных тестов сервиса Scrapper, поднимающих Spring-контекст.
 *
 * <p>Поднимает Testcontainers (Postgres + Kafka) и подставляет
 * {@code spring.kafka.bootstrap-servers} динамически из Kafka-контейнера,
 * перекрывая значение из application.yaml / application-test.yaml.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public class AbstractIntegrationTest {

    /** Динамически подставляет bootstrap-servers из Kafka Testcontainer. */
    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", TestcontainersConfiguration.KAFKA::getBootstrapServers);
    }
}
