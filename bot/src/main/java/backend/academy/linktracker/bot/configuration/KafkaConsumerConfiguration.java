package backend.academy.linktracker.bot.configuration;

import backend.academy.linktracker.bot.properties.KafkaConsumerProperties;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Конфигурация Kafka-консьюмера для Bot.
 *
 * <p>Обработка ошибок разделена на три категории:
 * <ol>
 *   <li>Ошибка десериализации - моментальный пропуск + DLQ</li>
 *   <li>Ошибка валидации - моментальный пропуск + DLQ</li>
 *   <li>Бизнес-ошибка - повторяем {@code retryAttempts} раз с паузой {@code retryBackoff}, затем DLQ</li>
 * </ol>
 */
@Configuration
@RequiredArgsConstructor
public class KafkaConsumerConfiguration {

    private final KafkaProperties kafkaProperties;
    private final KafkaConsumerProperties consumerProperties;

    /** Фабрика консьюмеров для получения уведомлений об обновлении ссылок. */
    @Bean
    public ConsumerFactory<String, String> linkUpdateConsumerFactory() {
        var props = kafkaProperties.buildConsumerProperties();

        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, consumerProperties.getGroupId());

        return new DefaultKafkaConsumerFactory<>(props);
    }

    /** KafkaTemplate для отправки сообщений в DLQ (Dead Letter Queue). */
    @Bean("dlqKafkaTemplate")
    public KafkaTemplate<String, String> dlqKafkaTemplate() {
        var props = kafkaProperties.buildProducerProperties();

        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(props));
    }

    /**
     * Обработчик ошибок с политикой повторных попыток и DLQ.
     *
     * <p>{@link DeadLetterPublishingRecoverer} вызывается, когда все повторные попытки исчерпаны.
     * Он публикует «сломанное» сообщение в DLQ-топик через {@code dlqKafkaTemplate}.
     *
     * <p>{@link FixedBackOff} задаёт паузу между попытками и их количество.
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(
        KafkaTemplate<String, String> dlqKafkaTemplate
    ) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
            dlqKafkaTemplate,
            // Определяем имя DLQ-топика независимо от оригинального
            (_, _) -> new TopicPartition(
                consumerProperties.getDlqTopic(), -1)
        );

        FixedBackOff backOff = new FixedBackOff(
            consumerProperties.getRetryBackoff().toMillis(),
            consumerProperties.getRetryAttempts()
        );

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, backOff);
        errorHandler.addNotRetryableExceptions(IllegalArgumentException.class);

        return errorHandler;
    }

    /**
     * Фабрика listener-контейнеров.
     *
     * <p>{@code AckMode.MANUAL_IMMEDIATE} - оффсет подтверждается сразу после вызова
     * {@code acknowledgment.acknowledge()} внутри listener-а.
     * Если listener бросит исключение до acknowledge - оффсет не сдвинется,
     * и {@link DefaultErrorHandler} обработает ошибку (retry или DLQ).
     */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> linkUpdateListenerContainerFactory(
        DefaultErrorHandler kafkaErrorHandler
    ) {
        var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
        factory.setConsumerFactory(linkUpdateConsumerFactory());
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        factory.setConcurrency(consumerProperties.getConcurrency());
        factory.setAutoStartup(true);
        return factory;
    }
}
