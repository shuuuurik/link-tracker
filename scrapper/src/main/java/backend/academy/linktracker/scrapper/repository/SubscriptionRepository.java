package backend.academy.linktracker.scrapper.repository;

import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import java.util.List;
import java.util.Optional;

/**
 * Репозиторий для управления подписками чатов на URL.
 * Каждая подписка привязана к конкретному чату и URL.
 */
public interface SubscriptionRepository {

    /**
     * Сохраняет новую подписку.
     * Вызывающий код (сервис) обязан предварительно получить или создать
     * {@link TrackedUrl} через {@link TrackedUrlRepository#getOrCreate}.
     *
     * @param chatId     идентификатор чата
     * @param trackedUrl объект URL, уже существующий в {@link TrackedUrlRepository}
     * @param tags       пользовательские теги (может быть пустым списком)
     * @return созданная подписка
     */
    Subscription save(long chatId, TrackedUrl trackedUrl, List<String> tags);

    /**
     * Находит подписку чата на конкретный URL
     *
     * @param chatId идентификатор чата
     * @param url    URL ресурса
     * @return {@link Optional} с найденной подпиской или пустой
     */
    Optional<Subscription> findByChatIdAndUrl(long chatId, String url);

    /**
     * Возвращает все подписки чата
     *
     * @param chatId идентификатор чата
     * @return список подписок, пустой если чат ничего не отслеживает
     */
    List<Subscription> findAllByChatId(long chatId);

    /**
     * Возвращает все подписки чата, содержащие указанный тег.
     * Используется для фильтрации списка отслеживаемых ссылок пользователя.
     *
     * @param chatId идентификатор чата
     * @param tag    тег для фильтрации (регистрозависимый)
     * @return список подписок, пустой если чат ничего не отслеживает
     */
    List<Subscription> findAllByChatIdAndTag(long chatId, String tag);

    /**
     * Возвращает все подписки на данный URL по всем чатам
     *
     * @param url URL ресурса
     * @return список подписок, пустой если никто не отслеживает этот URL
     */
    List<Subscription> findAllByUrl(String url);

    /**
     * Удаляет подписку чата на URL
     *
     * @param chatId идентификатор чата
     * @param url    URL ресурса
     * @return {@link Optional} с удалённой подпиской или пустой если не найдена
     */
    Optional<Subscription> deleteByChatIdAndUrl(long chatId, String url);

    /**
     * Удаляет все подписки чата (вызывается при удалении чата)
     *
     * @param chatId идентификатор чата
     */
    void deleteAllByChatId(long chatId);
}
