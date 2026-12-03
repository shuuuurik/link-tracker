package backend.academy.linktracker.scrapper.repository;

import backend.academy.linktracker.scrapper.entity.TrackedUrl;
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
