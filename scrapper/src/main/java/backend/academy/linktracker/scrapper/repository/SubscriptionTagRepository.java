package backend.academy.linktracker.scrapper.repository;

import java.util.List;

/**
 * Репозиторий для управления тегами подписок независимо от самих подписок.
 * Позволяет добавлять и удалять теги без пересоздания подписки
 */
public interface SubscriptionTagRepository {

    /**
     * Добавляет тег к подписке.
     * Если такой тег уже есть — игнорирует (не бросает исключение).
     *
     * @param subscriptionId id подписки
     * @param tag            тег для добавления
     */
    void addTag(long subscriptionId, String tag);

    /**
     * Удаляет конкретный тег из подписки.
     *
     * @param subscriptionId id подписки
     * @param tag            тег для удаления
     * @return true если тег был удалён, false если не найден
     */
    boolean removeTag(long subscriptionId, String tag);

    /**
     * Возвращает все теги подписки.
     *
     * @param subscriptionId id подписки
     * @return список тегов, пустой если тегов нет
     */
    List<String> findTagsBySubscriptionId(long subscriptionId);

    /**
     * Удаляет все теги подписки.
     * Используется при пересоздании набора тегов.
     *
     * @param subscriptionId id подписки
     */
    void removeAllTags(long subscriptionId);
}
