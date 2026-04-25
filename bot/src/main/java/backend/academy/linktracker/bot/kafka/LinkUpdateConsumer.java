package backend.academy.linktracker.bot.kafka;

import backend.academy.linktracker.bot.dto.LinkUpdate;
import backend.academy.linktracker.bot.telegram.TelegramUpdateHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Kafka-консьюмер уведомлений об обновлении ссылок.
 *
 * <p>Читает JSON-строки из топика {@code link-updates}, десериализует их
 * в {@link LinkUpdate} и передаёт в {@link TelegramUpdateHandler} для рассылки.
 *
 * <p>Обработка ошибок:
 * <ol>
 *   <li>Ошибка десериализации - бросаем {@link IllegalArgumentException} -> non-retryable -> сразу в DLQ</li>
 *   <li>Ошибка валидации - бросаем {@link IllegalArgumentException} -> non-retryable -> сразу в DLQ</li>
 *   <li>бросаем {@link RuntimeException} -> retryable -> N повторов, затем DLQ</li>
 * </ol>
 */
@Component
@Slf4j
@RequiredArgsConstructor
@Validated
public class LinkUpdateConsumer {

    private final TelegramUpdateHandler telegramUpdateHandler;
    private final JsonMapper jsonMapper;

    /**
     * Обрабатывает одно уведомление об обновлении ссылки.
     *
     * <p>Поток обработки:
     * <ol>
     *   <li>Получаем сырую JSON-строку из Kafka ({@code ConsumerRecord<String, String>})</li>
     *   <li>Десериализуем в {@link LinkUpdate} через {@link JsonMapper}</li>
     *   <li>Валидируем обязательные поля</li>
     *   <li>Передаём в {@link TelegramUpdateHandler} для отправки в Telegram</li>
     *   <li>Подтверждаем оффсет через {@code acknowledgment.acknowledge()}</li>
     * </ol>
     *
     * <p>Если любой шаг бросает исключение — оффсет НЕ подтверждается,
     * и {@link org.springframework.kafka.listener.DefaultErrorHandler} решает,
     * повторять ли обработку или отправить сообщение в DLQ.
     *
     * @param record         сырая запись Kafka (ключ = URL, значение = JSON-строка LinkUpdate)
     * @param acknowledgment объект для ручного подтверждения оффсета
     */
    @KafkaListener(
            topics = "${app.kafka.notifications-topic}",
            containerFactory = "linkUpdateListenerContainerFactory"
    )
    public void consume(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        log.atInfo()
                .addKeyValue("topic", record.topic())
                .addKeyValue("partition", record.partition())
                .addKeyValue("offset", record.offset())
                .addKeyValue("key", record.key())
                .log("Received message from Kafka");

        // Десериализация JSON -> LinkUpdate
        LinkUpdate update = deserialize(record.value());

        validate(update);

        // Делегируем обработку тому же хендлеру, что и HTTP-контроллер
        telegramUpdateHandler.sendLinkUpdate(update);

        // Подтверждаем оффсет только после успешной обработки
        acknowledgment.acknowledge();

        log.atDebug().addKeyValue("url", update.url()).log("Link update processed and offset acknowledged");
    }

    /**
     * Десериализует JSON-строку в {@link LinkUpdate}.
     *
     * <p>При ошибке парсинга бросает {@link IllegalArgumentException} —
     * это non-retryable исключение, сообщение сразу уйдёт в DLQ.
     *
     * @param json JSON-строка из Kafka
     * @return десериализованный объект
     * @throws IllegalArgumentException если JSON невалиден
     */
    private LinkUpdate deserialize(String json) {
        try {
            return jsonMapper.readValue(json, LinkUpdate.class);
        } catch (JacksonException e) {
            log.atError()
                    .addKeyValue("json", json)
                    .addKeyValue("error", e.getMessage())
                    .log("Failed to deserialize LinkUpdate from JSON — sending to DLQ");
            throw new IllegalArgumentException("Invalid JSON in Kafka message: " + e.getMessage(), e);
        }
    }

    /**
     * Проверяет обязательные поля {@link LinkUpdate}.
     * При невалидных данных бросает {@link IllegalArgumentException} — non-retryable, сразу в DLQ.
     *
     * @param update десериализованный объект
     * @throws IllegalArgumentException если обязательные поля отсутствуют
     */
    private void validate(LinkUpdate update) {
        if (update.url() == null || update.url().isBlank()) {
            throw new IllegalArgumentException("LinkUpdate.url is null or blank");
        }
        if (update.tgChatIds() == null || update.tgChatIds().isEmpty()) {
            throw new IllegalArgumentException("LinkUpdate.tgChatIds is null or empty");
        }
    }
}
