package backend.academy.linktracker.scrapper.entity;

import java.time.OffsetDateTime;
import lombok.Builder;

/**
 * Отслеживаемый URL со временем последнего известного обновления
 *
 * @param id            уникальный идентификатор
 * @param url           URL ресурса (уникален)
 * @param lastUpdatedAt время последнего обновления контента на этом URL; null при первичном сохранении
 */
@Builder
public record TrackedUrl(Long id, String url, OffsetDateTime lastUpdatedAt) {}
