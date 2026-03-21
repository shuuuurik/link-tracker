package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.client.BotClient;
import backend.academy.linktracker.scrapper.client.GitHubClient;
import backend.academy.linktracker.scrapper.client.GitHubRepoResponse;
import backend.academy.linktracker.scrapper.client.StackOverflowClient;
import backend.academy.linktracker.scrapper.client.StackOverflowResponse;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.properties.StackoverflowProperties;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.util.GitHubUrlParser;
import backend.academy.linktracker.scrapper.util.StackOverflowUrlParser;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Планировщик периодической проверки отслеживаемых URL
 * <p>
 * Итерирует по уникальным URL (не по чатам), что позволяет:
 * <ul>
 *   <li>делать ровно один запрос к внешнему API на URL, а не по запросу на чат</li>
 *   <li>отправлять одно уведомление со списком всех подписанных чатов</li>
 * </ul>
 */
@Component
@Slf4j
@RequiredArgsConstructor
@EnableScheduling
public class LinkUpdateScheduler {

    private static final int BATCH_SIZE = 100;

    private final SubscriptionRepository subscriptionRepository;
    private final TrackedUrlRepository trackedUrlRepository;
    private final GitHubClient gitHubClient;
    private final StackOverflowClient stackOverflowClient;
    private final StackoverflowProperties stackoverflowProperties;
    private final BotClient botClient;

    @Scheduled(fixedRateString = "#{@applicationProperties.scheduler.interval.toMillis()}")
    public void checkUpdates() {
        log.atInfo().log("Starting scheduled link update check");

        long total = trackedUrlRepository.countAllUrls();
        int offset = 0;

        while (offset < total) {
            List<String> batch = trackedUrlRepository.findAllUrlsPaged(BATCH_SIZE, offset);
            if (batch.isEmpty()) break;
            for (String url : batch) {
                try {
                    checkUrl(url);
                } catch (RestClientException e) {
                    log.atWarn()
                            .addKeyValue("url", url)
                            .addKeyValue("error", e.getMessage())
                            .log("External API call failed, skipping url");
                } catch (Exception e) {
                    log.atError()
                            .addKeyValue("url", url)
                            .addKeyValue("error", e.getMessage())
                            .log("Unexpected error while checking url");
                }
            }

            offset += BATCH_SIZE;
        }

        log.atInfo().log("Scheduled link update check finished");
    }

    /**
     * Проверяет один URL: запрашивает свежую дату, сравнивает с сохранённой,
     * при обнаружении обновления уведомляет Bot со списком всех чатов, подписанных на этот URL
     *
     * @param url URL для проверки
     */
    private void checkUrl(String url) {
        OffsetDateTime newDate = fetchLastUpdated(url).orElse(null);
        if (newDate == null) {
            // Не смогли определить тип URL
            log.atDebug().addKeyValue("url", url).log("Could not determine update date, skipping");
            return;
        }

        OffsetDateTime knownDate = trackedUrlRepository
                .findByUrl(url)
                .map(TrackedUrl::lastUpdatedAt)
                .orElse(null);

        if (knownDate == null) {
            // Первый раз видим эту ссылку
            trackedUrlRepository.updateLastUpdated(url, newDate);
            log.atDebug().addKeyValue("url", url).log("First check for link, storing initial date");
            return;
        }

        if (newDate.isAfter(knownDate)) {
            // Собираем chatId всех подписчиков данного URL
            List<Long> chatIds = subscriptionRepository.findAllByUrl(url).stream()
                    .map(Subscription::chatId)
                    .toList();

            trackedUrlRepository.updateLastUpdated(url, newDate);

            log.atInfo()
                    .addKeyValue("url", url)
                    .addKeyValue("chatCount", chatIds.size())
                    .addKeyValue("prevDate", knownDate)
                    .addKeyValue("newDate", newDate)
                    .log("Update detected, notifying bot");

            botClient.sendUpdate(LinkUpdate.builder()
                    .url(url)
                    .description("Обнаружено обновление")
                    .tgChatIds(chatIds)
                    .build());
        }
    }

    /**
     * Определяет тип URL и запрашивает дату последнего обновления из соответствующего API
     *
     * @param url URL для проверки
     * @return {@link Optional} с датой последнего обновления, или пустой если тип URL неизвестен
     */
    private Optional<OffsetDateTime> fetchLastUpdated(String url) {
        return GitHubUrlParser.parse(url)
                .flatMap(this::fetchGitHubDate) // Если парсится, идем в GitHub API
                .or(() -> StackOverflowUrlParser.parse(url)
                        .flatMap(this::fetchStackOverflowDate)); // Иначе если парсится, идем в StackOverflow
    }

    /**
     * Запрашивает дату последнего обновления репозитория GitHub.
     * Использует максимум из pushed_at и updated_at — что позже, то актуальнее
     *
     * @param coords координаты репозитория
     * @return {@link Optional} с датой или пустой при ошибке парсинга ответа
     */
    private Optional<OffsetDateTime> fetchGitHubDate(GitHubUrlParser.RepoCoordinates coords) {
        GitHubRepoResponse response = gitHubClient.getRepository(coords.owner(), coords.repo());

        return Stream.of(response.updatedAt(), response.pushedAt())
                .filter(Objects::nonNull)
                .max(OffsetDateTime::compareTo);
    }

    /**
     * Запрашивает дату последней активности вопроса на StackOverflow
     *
     * @param questionId числовой id вопроса
     * @return {@link Optional} с датой или пустой если вопрос не найден или ответ некорректен
     */
    private Optional<OffsetDateTime> fetchStackOverflowDate(long questionId) {
        StackOverflowResponse response = stackOverflowClient.getQuestion(
                String.valueOf(questionId),
                "stackoverflow",
                stackoverflowProperties.getKey(),
                stackoverflowProperties.getAccessToken());

        if (response == null || response.items() == null || response.items().isEmpty()) {
            return Optional.empty();
        }

        return Optional.ofNullable(response.items().getFirst().lastActivityDate());
    }
}
