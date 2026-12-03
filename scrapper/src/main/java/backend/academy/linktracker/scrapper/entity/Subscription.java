package backend.academy.linktracker.scrapper.entity;

import java.util.List;
import lombok.Builder;

/**
 * Подписка конкретного чата на отслеживаемый URL.
 * Хранит пользовательские метаданные (теги) для данной подписки
 *
 * @param id   уникальный идентификатор
 * @param chatId    идентификатор чата-подписчика
 * @param trackedUrl отслеживаемый URL с его глобальным состоянием
 * @param tags теги, заданные пользователем
 */
@Builder
public record Subscription(Long id, long chatId, TrackedUrl trackedUrl, List<String> tags) {}
