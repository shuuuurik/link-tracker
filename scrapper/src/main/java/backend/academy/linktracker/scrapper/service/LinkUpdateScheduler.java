package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.client.GitHubClient;
import backend.academy.linktracker.scrapper.client.GitHubIssueResponse;
import backend.academy.linktracker.scrapper.client.StackOverflowAnswerResponse;
import backend.academy.linktracker.scrapper.client.StackOverflowClient;
import backend.academy.linktracker.scrapper.client.StackOverflowCommentResponse;
import backend.academy.linktracker.scrapper.client.StackOverflowResponse;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.properties.ApplicationProperties;
import backend.academy.linktracker.scrapper.properties.StackoverflowProperties;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.util.GitHubUrlParser;
import backend.academy.linktracker.scrapper.util.StackOverflowUrlParser;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * Планировщик периодической проверки отслеживаемых URL.
 * <p>
 * Особенности:
 * <ul>
 *   <li>Батчевая обработка - размер батча из конфига</li>
 *   <li>Ошибка одной ссылки не прерывает обработку остальных</li>
 *   <li>Уведомления отправляются через {@link NotificationSender}</li>
 *   <li>Форматирование текста уведомлений в {@link UpdateMessageFormatter}</li>
 *   <li>При первом запуске для новой ссылки дата инициализируется без отправки уведомлений</li>
 * </ul>
 */
@Service
@Slf4j
@RequiredArgsConstructor
@EnableScheduling
public class LinkUpdateScheduler {

    private final SubscriptionRepository subscriptionRepository;
    private final TrackedUrlRepository trackedUrlRepository;
    private final GitHubClient gitHubClient;
    private final StackOverflowClient stackOverflowClient;
    private final StackoverflowProperties stackoverflowProperties;
    private final NotificationSender notificationSender;
    private final UpdateMessageFormatter messageFormatter;
    private final ApplicationProperties applicationProperties;

    /**
     * Точка входа планировщика. Запускается с интервалом из конфигурации.
     * Итерирует по всем отслеживаемым URL пакетами размером {@code batchSize},
     * обрабатывает каждый URL независимо: ошибка одного не останавливает остальные.
     */
    @Scheduled(fixedRateString = "#{@applicationProperties.scheduler.interval.toMillis()}")
    public void checkUpdates() {
        int batchSize = applicationProperties.getScheduler().getBatchSize();
        log.atInfo().addKeyValue("batchSize", batchSize).log("Starting scheduled link update check");

        long total = trackedUrlRepository.countAllUrls();
        int offset = 0;

        while (offset < total) {
            List<String> batch = trackedUrlRepository.findAllUrlsPaged(batchSize, offset);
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

            offset += batchSize;
        }

        log.atInfo().log("Scheduled link update check finished");
    }

    /**
     * Определяет тип URL и направляет его на соответствующий обработчик.
     * Если URL не распознан как GitHub или StackOverflow - молча пропускается.
     *
     * @param url URL для проверки
     */
    private void checkUrl(String url) {
        GitHubUrlParser.parse(url)
                .ifPresentOrElse(coords -> checkGitHub(url, coords), () -> StackOverflowUrlParser.parse(url)
                        .ifPresent(questionId -> checkStackOverflow(url, questionId)));
    }

    /**
     * Проверяет GitHub-репозиторий на появление новых Issues или Pull Requests.
     *
     * <p>Логика:
     * <ol>
     *   <li>Читает {@code last_updated_at} из БД</li>
     *   <li>Если дата не установлена - вызывает {@link #initializeGitHubDate} и выходит</li>
     *   <li>Запрашивает у GitHub Issues/PRs с датой создания позже {@code knownDate}</li>
     *   <li>Для каждого нового события формирует уведомление и отправляет через {@link NotificationSender}</li>
     *   <li>Обновляет {@code last_updated_at} до даты самого позднего события</li>
     * </ol>
     *
     * @param url    исходный URL подписки (сохраняется в уведомлении)
     * @param coords распарсенные координаты репозитория {@code owner/repo}
     */
    private void checkGitHub(String url, GitHubUrlParser.RepoCoordinates coords) {
        OffsetDateTime knownDate = getKnownDate(url);

        // Если первый раз - инициализация даты и выход
        if (knownDate == null) {
            initializeGitHubDate(url, coords);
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
                    .log("GitHub API unavailable");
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
     * Инициализирует {@code last_updated_at} для нового GitHub-репозитория.
     * Запрашивает метаданные репозитория и сохраняет {@code updated_at} -
     * чтобы следующий запуск знал, с какой даты искать новые события.
     * Уведомления при первом запуске не отправляются.
     *
     * @param url    исходный URL подписки
     * @param coords распарсенные координаты репозитория
     */
    private void initializeGitHubDate(String url, GitHubUrlParser.RepoCoordinates coords) {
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

    /**
     * Проверяет вопрос на StackOverflow на появление новых ответов и комментариев.
     *
     * <p>Логика:
     * <ol>
     *   <li>Запрашивает метаданные вопроса для получения заголовка</li>
     *   <li>Если дата не установлена - сохраняет {@code last_activity_date} и выходит</li>
     *   <li>Запрашивает новые ответы и комментарии через отдельные вызовы API</li>
     *   <li>Для каждого события отправляет уведомление через {@link NotificationSender}</li>
     *   <li>Обновляет {@code last_updated_at} до максимальной даты из всех новых событий</li>
     * </ol>
     *
     * @param url        исходный URL подписки
     * @param questionId числовой идентификатор вопроса на SO
     */
    private void checkStackOverflow(String url, long questionId) {
        OffsetDateTime knownDate = getKnownDate(url);

        // Получение заголовка вопроса - он нужен для форматирования любого уведомления
        StackOverflowResponse questionResponse;
        try {
            questionResponse = stackOverflowClient.getQuestion(
                    String.valueOf(questionId),
                    "stackoverflow",
                    stackoverflowProperties.getKey(),
                    stackoverflowProperties.getAccessToken());
        } catch (RestClientException e) {
            log.atWarn().addKeyValue("url", url).log("StackOverflow API unavailable");
            return;
        }

        if (questionResponse == null
                || questionResponse.items() == null
                || questionResponse.items().isEmpty()) return;

        String questionTitle = questionResponse.items().getFirst().title();

        if (knownDate == null) {
            initializeStackOverflowDate(url, questionResponse);
            return;
        }

        List<Long> chatIds = getChatIds(url);
        if (chatIds.isEmpty()) return;

        long fromdate = knownDate.toEpochSecond();

        // Обработка ответов и комментариев независимо: ошибка одного запроса не блокирует второй
        OffsetDateTime latestDate =
                processStackOverflowAnswers(url, questionId, questionTitle, chatIds, fromdate, knownDate);
        latestDate = processStackOverflowComments(url, questionId, questionTitle, chatIds, fromdate, latestDate);

        // Обновление даты только если что-то найдено
        if (latestDate.isAfter(knownDate)) {
            trackedUrlRepository.updateLastUpdated(url, latestDate);
        }
    }

    /**
     * Инициализирует {@code last_updated_at} для нового вопроса StackOverflow.
     * Сохраняет {@code last_activity_date} вопроса.
     * Уведомления не отправляются.
     *
     * @param url              исходный URL подписки
     * @param questionResponse ответ от SO API с метаданными вопроса
     */
    private void initializeStackOverflowDate(String url, StackOverflowResponse questionResponse) {
        OffsetDateTime activityDate = questionResponse.items().getFirst().lastActivityDate();
        trackedUrlRepository.updateLastUpdated(url, Objects.requireNonNullElseGet(activityDate, OffsetDateTime::now));
        log.atDebug().addKeyValue("url", url).log("SO: first check, storing initial date");
    }

    /**
     * Запрашивает новые ответы на вопрос и отправляет уведомления.
     * Возвращает максимальную дату среди всех новых ответов (или {@code currentLatest} если ответов нет).
     *
     * @param url           исходный URL подписки
     * @param questionId    идентификатор вопроса
     * @param questionTitle заголовок вопроса для форматирования сообщения
     * @param chatIds       список chatId подписчиков, которым нужно отправить уведомления
     * @param fromdate      Unix timestamp - граница выборки (только события после этой даты)
     * @param currentLatest текущая максимальная дата; используется как baseline для сравнения
     * @return максимальная дата среди обработанных ответов; если ответов нет - возвращает {@code currentLatest}
     */
    private OffsetDateTime processStackOverflowAnswers(
            String url,
            long questionId,
            String questionTitle,
            List<Long> chatIds,
            long fromdate,
            OffsetDateTime currentLatest) {

        StackOverflowAnswerResponse answers;
        try {
            answers = stackOverflowClient.getAnswers(
                    String.valueOf(questionId),
                    "stackoverflow",
                    stackoverflowProperties.getKey(),
                    stackoverflowProperties.getAccessToken(),
                    "asc",
                    "creation",
                    fromdate);
        } catch (RestClientException e) {
            log.atWarn()
                    .addKeyValue("url", url)
                    .addKeyValue("error", e.getMessage())
                    .log("StackOverflow answers API unavailable");
            return currentLatest;
        }

        if (answers == null || answers.items() == null || answers.items().isEmpty()) {
            return currentLatest;
        }

        OffsetDateTime latestDate = currentLatest;
        for (StackOverflowAnswerResponse.AnswerItem answer : answers.items()) {
            String message = messageFormatter.formatStackOverflowAnswer(questionTitle, answer);
            notificationSender.sendUpdate(LinkUpdate.builder()
                    .url(url)
                    .description(message)
                    .tgChatIds(chatIds)
                    .build());

            OffsetDateTime answerDate = toOffsetDateTime(answer.creationDate());
            if (answerDate != null && answerDate.isAfter(latestDate)) {
                latestDate = answerDate;
            }
        }

        log.atInfo()
                .addKeyValue("url", url)
                .addKeyValue("newAnswers", answers.items().size())
                .log("SO: processed new answers");

        return latestDate;
    }

    /**
     * Запрашивает новые комментарии к вопросу и отправляет уведомления.
     * Возвращает максимальную дату среди всех новых комментариев (или {@code currentLatest} если нет).
     *
     * @param url           исходный URL подписки
     * @param questionId    идентификатор вопроса
     * @param questionTitle заголовок вопроса для форматирования сообщения
     * @param chatIds       список chatId подписчиков
     * @param fromdate      Unix timestamp - граница выборки
     * @param currentLatest текущая максимальная дата (уже обновлённая после обработки ответов)
     * @return максимальная дата среди обработанных комментариев; если комментариев нет - {@code currentLatest}
     */
    private OffsetDateTime processStackOverflowComments(
            String url,
            long questionId,
            String questionTitle,
            List<Long> chatIds,
            long fromdate,
            OffsetDateTime currentLatest) {

        StackOverflowCommentResponse comments;
        try {
            comments = stackOverflowClient.getComments(
                    String.valueOf(questionId),
                    "stackoverflow",
                    stackoverflowProperties.getKey(),
                    stackoverflowProperties.getAccessToken(),
                    "asc",
                    "creation",
                    fromdate);
        } catch (RestClientException e) {
            log.atWarn()
                    .addKeyValue("url", url)
                    .addKeyValue("error", e.getMessage())
                    .log("StackOverflow comments API unavailable");
            return currentLatest;
        }

        if (comments == null || comments.items() == null || comments.items().isEmpty()) {
            return currentLatest;
        }

        OffsetDateTime latestDate = currentLatest;
        for (StackOverflowCommentResponse.CommentItem comment : comments.items()) {
            String message = messageFormatter.formatStackOverflowComment(questionTitle, comment);
            notificationSender.sendUpdate(LinkUpdate.builder()
                    .url(url)
                    .description(message)
                    .tgChatIds(chatIds)
                    .build());

            OffsetDateTime commentDate = toOffsetDateTime(comment.creationDate());
            if (commentDate != null && commentDate.isAfter(latestDate)) {
                latestDate = commentDate;
            }
        }

        log.atInfo()
                .addKeyValue("url", url)
                .addKeyValue("newComments", comments.items().size())
                .log("SO: processed new comments");

        return latestDate;
    }

    // ===== Вспомогательные методы =====

    /**
     * Читает дату последней известной активности для данного URL из репозитория.
     *
     * @param url URL ресурса
     * @return дата последнего обновления, или {@code null} если URL ещё не инициализирован
     */
    private OffsetDateTime getKnownDate(String url) {
        return trackedUrlRepository
                .findByUrl(url)
                .map(TrackedUrl::lastUpdatedAt)
                .orElse(null);
    }

    /**
     * Возвращает список Telegram chat ID всех чатов, подписанных на данный URL.
     *
     * @param url URL ресурса
     * @return список chat ID; пустой список если подписчиков нет
     */
    private List<Long> getChatIds(String url) {
        return subscriptionRepository.findAllByUrl(url).stream()
                .map(Subscription::chatId)
                .toList();
    }

    /**
     * Конвертирует Unix timestamp (секунды) в {@link OffsetDateTime} с UTC-зоной.
     * Используется для преобразования дат из Stack Exchange API.
     *
     * @param epochSecond Unix timestamp в секундах; может быть {@code null}
     * @return дата-время в UTC, или {@code null} если входное значение {@code null}
     */
    private OffsetDateTime toOffsetDateTime(Long epochSecond) {
        if (epochSecond == null) return null;
        return Instant.ofEpochSecond(epochSecond).atOffset(ZoneOffset.UTC);
    }
}
