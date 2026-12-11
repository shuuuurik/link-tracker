package backend.academy.linktracker.scrapper.properties;

/** Доступные реализации отправки уведомлений из Scrapper в Bot. */
public enum NotificationTransport {
    /** Синхронная отправка через REST POST /updates */
    HTTP,
    /** Асинхронная отправка через Apache Kafka */
    KAFKA
}
