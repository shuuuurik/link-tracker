package backend.academy.linktracker.scrapper.repository;

import backend.academy.linktracker.scrapper.model.TrackedUrl;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Репозиторий для управления отслеживаемыми URL (не привязаны к конкретному чату) */
public interface TrackedUrlRepository {

    /**
     * Возвращает все уникальные URL
     *
     * @return список уникальных URL-строк
     */
    List<String> findAllUrls();

    /**
     * Возвращает порцию уникальных URL-строк для постраничной обработки.
     * Используется планировщиком для предотвращения перегрузки памяти при большом количестве ссылок.
     *
     * @param limit  максимальное количество записей в выборке (размер страницы)
     * @param offset количество записей, которые нужно пропустить (смещение от начала)
     * @return список уникальных URL-строк для текущей страницы
     */
    List<String> findAllUrlsPaged(int limit, int offset);

    /**
     * Возвращает общее количество уникальных URL в системе.
     * Используется для вычисления общего количества страниц при пагинации.
     *
     * @return общее количество записей
     */
    long countAllUrls();

    /**
     * Находит запись по URL
     *
     * @param url URL ресурса
     * @return {@link Optional} с найденной записью или пустой
     */
    Optional<TrackedUrl> findByUrl(String url);

    /**
     * Сохраняет новую запись URL с {@code lastUpdatedAt = null}.
     * Если URL уже существует — возвращает существующую запись без изменений
     *
     * @param url URL ресурса
     * @return сохранённая или уже существующая запись
     */
    TrackedUrl getOrCreate(String url);

    /**
     * Обновляет дату последнего обновления для URL
     *
     * @param url           URL ресурса
     * @param lastUpdatedAt новая дата обновления
     */
    void updateLastUpdated(String url, OffsetDateTime lastUpdatedAt);
}
