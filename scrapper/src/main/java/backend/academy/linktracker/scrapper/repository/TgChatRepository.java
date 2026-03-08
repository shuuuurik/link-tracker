package backend.academy.linktracker.scrapper.repository;

import java.util.Set;

/** Репозиторий для управления зарегистрированными Telegram-чатами */
public interface TgChatRepository {
    /** Сохраняет новый чат */
    void save(long chatId);

    /** Проверяет, зарегистрирован ли чат */
    boolean exists(long chatId);

    /** Удаляет чат */
    void delete(long chatId);

    /** Возвращает идентификаторы всех зарегистрированных чатов */
    Set<Long> findAll();
}
