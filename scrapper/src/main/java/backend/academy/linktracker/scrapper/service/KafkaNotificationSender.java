package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.properties.KafkaNotificationsProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Реализация {@link NotificationSender} через Apache Kafka.
 *
 * <p>Сериализует {@link LinkUpdate} в JSON-строку через {@link JsonMapper}
 * и отправляет в топик {@code link-updates} асинхронно.
 */
@Slf4j
@RequiredArgsConstructor
public class KafkaNotificationSender implements NotificationSender {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final KafkaNotificationsProperties properties;
    private final JsonMapper jsonMapper;

    /**
     * Сериализует {@link LinkUpdate} в JSON и отправляет в Kafka-топик.
     *
     * @param update уведомление об обновлении ссылки
     */
    @Override
    public void sendUpdate(LinkUpdate update) {
        final String json;
        try {
            json = jsonMapper.writeValueAsString(update);
        } catch (JacksonException e) {
            log.atError()
                .addKeyValue("url", update.url())
                .addKeyValue("error", e.getMessage())
                .log("Failed to serialize LinkUpdate to JSON");
            return;
        }

        kafkaTemplate.send(properties.getTopic(), update.url(), json)
            .whenComplete((result, ex) -> {
                if (ex != null) {
                    log.atError()
                        .addKeyValue("url", update.url())
                        .addKeyValue("topic", properties.getTopic())
                        .addKeyValue("error", ex.getMessage())
                        .log("Failed to send notification to Kafka");
                } else {
                    log.atDebug()
                        .addKeyValue("url", update.url())
                        .addKeyValue("topic", properties.getTopic())
                        .addKeyValue("partition", result.getRecordMetadata().partition())
                        .addKeyValue("offset", result.getRecordMetadata().offset())
                        .log("Notification sent to Kafka");
                }
            });
    }
}
