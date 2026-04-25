package backend.academy.linktracker.bot.properties;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import java.time.Duration;

@ConfigurationProperties(prefix = "app.kafka")
@Validated
@Getter
@Setter
@NoArgsConstructor
public class KafkaConsumerProperties {

    /** Имя топика с уведомлениями (должно совпадать с настройкой Scrapper). */
    @NotEmpty
    private String notificationsTopic = "link-updates";

    /**
     * Имя топика для мёртвых писем (сообщения, которые не удалось обработать).
     * Сюда попадают сообщения, которые не удалось обработать после всех повторных попыток,
     * а также сообщения с ошибками десериализации/валидации.
     */
    @NotEmpty
    private String dlqTopic = "link-updates-dlq";

    /** Идентификатор consumer group. Все экземпляры Bot с одинаковым groupId делят партиции между собой. */
    @NotEmpty
    private String groupId = "bot-consumers";

    /**
     * Количество потоков-консьюмеров внутри одного JVM-процесса.
     * Соответствует числу партиций, читаемых параллельно. Оптимальное значение = числу партиций в топике.
     * Не имеет смысла ставить больше числа партиций в топике.
     */
    @Min(1)
    private int concurrency = 3;

    /** Максимальное число повторных попыток при бизнес-ошибке до отправки сообщения в DLQ. */
    @Min(0)
    private int retryAttempts = 3;

    /** Задержка между повторными попытками обработки. */
    @NotNull
    private Duration retryBackoff = Duration.ofSeconds(1);
}
