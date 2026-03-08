package backend.academy.linktracker.scrapper.repository;

/** Репозиторий для управления зарегистрированными Telegram-чатами */
public interface TgChatRepository {
    /** Сохраняет новый чат */
    void save(long chatId);

    /** Проверяет, зарегистрирован ли чат */
    boolean exists(long chatId);

    /** Удаляет чат */
    void delete(long chatId);
}
