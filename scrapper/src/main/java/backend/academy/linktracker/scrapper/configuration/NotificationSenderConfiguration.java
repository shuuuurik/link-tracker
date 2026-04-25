package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.scrapper.client.BotClient;
import backend.academy.linktracker.scrapper.properties.KafkaNotificationsProperties;
import backend.academy.linktracker.scrapper.service.HttpNotificationSender;
import backend.academy.linktracker.scrapper.service.KafkaNotificationSender;
import backend.academy.linktracker.scrapper.service.NotificationSender;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Выбор реализации {@link NotificationSender} на основе конфигурации.
 *
 * <p>Значение {@code app.notification-transport}:
 * <ul>
 *   <li>{@code KAFKA} - асинхронная отправка через Kafka</li>
 *   <li>{@code HTTP} - синхронная отправка через REST</li>
 * </ul>
 */
@Configuration
public class NotificationSenderConfiguration {

    @Bean
    @ConditionalOnProperty(name = "app.notification-transport", havingValue = "KAFKA")
    public NotificationSender kafkaNotificationSender(
        KafkaTemplate<String, String> kafkaTemplate,
        KafkaNotificationsProperties properties,
        JsonMapper objectMapper
    ) {
        return new KafkaNotificationSender(kafkaTemplate, properties, objectMapper);
    }

    @Bean
    @ConditionalOnProperty(name = "app.notification-transport", havingValue = "HTTP")
    public NotificationSender httpNotificationSender(BotClient botClient) {
        return new HttpNotificationSender(botClient);
    }
}
