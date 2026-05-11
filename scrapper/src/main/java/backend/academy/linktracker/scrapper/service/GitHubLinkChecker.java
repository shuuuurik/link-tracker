package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.client.GitHubClient;
import backend.academy.linktracker.scrapper.client.GitHubIssueResponse;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.util.GitHubUrlParser;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * Сервис проверки GitHub-репозиториев на появление новых Issues и Pull Requests.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class GitHubLinkChecker {

    private final GitHubClient gitHubClient;
    private final TrackedUrlRepository trackedUrlRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final NotificationSender notificationSender;
    private final UpdateMessageFormatter messageFormatter;

    /**
     * Проверяет GitHub-репозиторий на появление новых Issues или Pull Requests.
     *
     * <p>При первом вызове (дата не инициализирована) сохраняет текущую дату репозитория
     * без отправки уведомлений. При последующих вызовах запрашивает
     * события, созданные после сохранённой даты, и отправляет уведомление на каждое.
     *
     * @param url    исходный URL подписки
     * @param coords распарсенные координаты репозитория {@code owner/repo}
     */
    public void check(String url, GitHubUrlParser.RepoCoordinates coords) {
        OffsetDateTime knownDate = getKnownDate(url);

        if (knownDate == null) {
            initializeDate(url, coords);
            return;
        }

        String since = knownDate.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        List<GitHubIssueResponse> newItems;
        try {
            newItems = gitHubClient.getIssues(coords.owner(), coords.repo(), since, "all", "created", "asc");
        } catch (RestClientException e) {
            log.atWarn()
                    .addKeyValue("url", url)
                    .addKeyValue("error", e.getMessage())
                    .log("GitHub issues API unavailable");
            return;
        }

        if (newItems == null || newItems.isEmpty()) return;

        List<Long> chatIds = getChatIds(url);
        if (chatIds.isEmpty()) return;

        OffsetDateTime latestDate = knownDate;
        for (GitHubIssueResponse item : newItems) {
            String message = messageFormatter.formatGitHubIssue(item);
            notificationSender.sendUpdate(LinkUpdate.builder()
                    .url(url)
                    .description(message)
                    .tgChatIds(chatIds)
                    .build());

            if (item.createdAt() != null && item.createdAt().isAfter(latestDate)) {
                latestDate = item.createdAt();
            }
        }

        trackedUrlRepository.updateLastUpdated(url, latestDate);
        log.atInfo()
                .addKeyValue("url", url)
                .addKeyValue("newItems", newItems.size())
                .log("GitHub: processed new items");
    }

    /**
     * Инициализирует дату для нового репозитория.
     * Запрашивает метаданные репозитория, сохраняет {@code updated_at}.
     * Уведомления не отправляются.
     *
     * @param url    исходный URL подписки
     * @param coords координаты репозитория
     */
    private void initializeDate(String url, GitHubUrlParser.RepoCoordinates coords) {
        try {
            var repo = gitHubClient.getRepository(coords.owner(), coords.repo());
            OffsetDateTime date = repo.updatedAt() != null ? repo.updatedAt() : OffsetDateTime.now();
            trackedUrlRepository.updateLastUpdated(url, date);
            log.atDebug().addKeyValue("url", url).log("GitHub: first check, storing initial date");
        } catch (RestClientException e) {
            log.atWarn()
                    .addKeyValue("url", url)
                    .addKeyValue("error", e.getMessage())
                    .log("GitHub: could not initialize date, will retry next tick");
        }
    }

    private OffsetDateTime getKnownDate(String url) {
        return trackedUrlRepository
                .findByUrl(url)
                .map(TrackedUrl::lastUpdatedAt)
                .orElse(null);
    }

    private List<Long> getChatIds(String url) {
        return subscriptionRepository.findAllByUrl(url).stream()
                .map(Subscription::chatId)
                .toList();
    }
}
