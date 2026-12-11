package backend.academy.linktracker.scrapper.properties;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Конфигурация топика Kafka для отправки уведомлений об обновлении ссылок. */
@ConfigurationProperties(prefix = "app.kafka.notifications")
@Validated
@Getter
@Setter
@NoArgsConstructor
public class KafkaNotificationsProperties {

    /** Имя топика, в который Scrapper отправляет уведомления. Bot читает из этого же топика. */
    @NotEmpty
    private String topic = "link-updates";

    /** Количество партиций топика. */
    @Min(1)
    @Max(100)
    private int partitions = 3;

    /** Фактор репликации: на скольких брокерах хранится каждая партиция. */
    @Min(1)
    @Max(3)
    private short replicationFactor = 3;

    public NewTopic toNewTopic() {
        return new NewTopic(topic, partitions, replicationFactor);
    }
}
