package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.properties.KafkaNotificationsProperties;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

/**
 * Конфигурация Kafka-продьюсера для Scrapper.
 *
 * <p>Создаёт:
 * <ul>
 *   <li>{@link KafkaTemplate} для отправки {@link LinkUpdate} в JSON-формате</li>
 *   <li>{@link NewTopic} для декларативного создания топика при старте приложения</li>
 * </ul>
 */
@Configuration
@RequiredArgsConstructor
public class KafkaProducerConfiguration {

    private final KafkaProperties kafkaProperties;
    private final KafkaNotificationsProperties notificationsProperties;

    /**
     * Фабрика продьюсеров для отправки уведомлений об обновлении ссылок.
     *
     * <p>Ключ сообщения - {@link String} (URL ссылки). Используется для партиционирования:
     * все уведомления об одном URL попадут в одну партицию и будут обработаны по порядку.
     *
     * <p>Значение - {@link LinkUpdate}, сериализованный в JSON-строку.
     */
    @Bean
    public ProducerFactory<String, String> linkUpdateProducerFactory() {
        var props = kafkaProperties.buildProducerProperties();

        // Serialization
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        return new DefaultKafkaProducerFactory<>(props);
    }

    /** Шаблон для отправки сообщений в Kafka. */
    @Bean
    public KafkaTemplate<String, String> linkUpdateKafkaTemplate() {
        return new KafkaTemplate<>(linkUpdateProducerFactory());
    }

    /** Создание топика уведомлений при старте приложения. */
    @Bean
    public NewTopic linkUpdatesTopic() {
        return notificationsProperties.toNewTopic();
    }
}
