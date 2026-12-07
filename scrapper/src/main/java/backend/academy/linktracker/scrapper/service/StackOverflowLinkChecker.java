package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.client.StackOverflowAnswerResponse;
import backend.academy.linktracker.scrapper.client.StackOverflowClient;
import backend.academy.linktracker.scrapper.client.StackOverflowCommentResponse;
import backend.academy.linktracker.scrapper.client.StackOverflowResponse;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.properties.StackoverflowProperties;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * Сервис проверки вопросов StackOverflow на появление новых ответов и комментариев.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class StackOverflowLinkChecker {

    private final StackOverflowClient stackOverflowClient;
    private final StackoverflowProperties stackoverflowProperties;
    private final TrackedUrlRepository trackedUrlRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final NotificationSender notificationSender;
    private final UpdateMessageFormatter messageFormatter;

    /**
     * Проверяет вопрос StackOverflow на появление новых ответов и комментариев.
     *
     * <p>Сначала запрашивает метаданные вопроса для получения заголовка.
     * При первом вызове сохраняет текущую дату репозитория без уведомлений.
     * При последующих - обрабатывает ответы и комментарии независимо:
     * ошибка одного запроса не блокирует второй.
     *
     * @param url        исходный URL подписки
     * @param questionId числовой идентификатор вопроса на StackOverflow
     */
    public void check(String url, long questionId) {
        OffsetDateTime knownDate = getKnownDate(url);

        StackOverflowResponse questionResponse;
        try {
            questionResponse = stackOverflowClient.getQuestion(
                    String.valueOf(questionId),
                    "stackoverflow",
                    stackoverflowProperties.getKey(),
                    stackoverflowProperties.getAccessToken());
        } catch (RestClientException e) {
            log.atWarn()
                    .addKeyValue("url", url)
                    .addKeyValue("error", e.getMessage())
                    .log("StackOverflow question API unavailable");
            return;
        }

        if (questionResponse == null
                || questionResponse.items() == null
                || questionResponse.items().isEmpty()) return;

        String questionTitle = questionResponse.items().getFirst().title();

        if (knownDate == null) {
            initializeDate(url, questionResponse);
            return;
        }

        List<Long> chatIds = getChatIds(url);
        if (chatIds.isEmpty()) return;

        long fromdate = knownDate.toEpochSecond();
        OffsetDateTime latestDate = processAnswers(url, questionId, questionTitle, chatIds, fromdate, knownDate);
        latestDate = processComments(url, questionId, questionTitle, chatIds, fromdate, latestDate);

        if (latestDate.isAfter(knownDate)) {
            trackedUrlRepository.updateLastUpdated(url, latestDate);
        }
    }

    /**
     * Инициализирует дату для нового вопроса.
     * Сохраняет {@code last_activity_date} вопроса. Уведомления не отправляются.
     *
     * @param url              исходный URL подписки
     * @param questionResponse ответ SO API с метаданными вопроса
     */
    private void initializeDate(String url, StackOverflowResponse questionResponse) {
        OffsetDateTime activityDate = questionResponse.items().getFirst().lastActivityDate();
        trackedUrlRepository.updateLastUpdated(url, Objects.requireNonNullElseGet(activityDate, OffsetDateTime::now));
        log.atDebug().addKeyValue("url", url).log("SO: first check, storing initial date");
    }

    /**
     * Запрашивает новые ответы и отправляет уведомления для каждого.
     * При ошибке API возвращает {@code currentLatest} без изменений.
     *
     * @param url           URL подписки
     * @param questionId    идентификатор вопроса
     * @param questionTitle заголовок вопроса для форматирования
     * @param chatIds       подписчики
     * @param fromdate      граница выборки (Unix timestamp)
     * @param currentLatest текущая максимальная дата
     * @return максимальная дата из новых ответов, или {@code currentLatest} если ответов нет
     */
    private OffsetDateTime processAnswers(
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

        if (answers == null || answers.items() == null || answers.items().isEmpty()) return currentLatest;

        OffsetDateTime latestDate = currentLatest;
        for (StackOverflowAnswerResponse.AnswerItem answer : answers.items()) {
            notificationSender.sendUpdate(LinkUpdate.builder()
                    .url(url)
                    .description(messageFormatter.formatStackOverflowAnswer(questionTitle, answer))
                    .tgChatIds(chatIds)
                    .build());
            OffsetDateTime answerDate = toOffsetDateTime(answer.creationDate());
            if (answerDate != null && answerDate.isAfter(latestDate)) latestDate = answerDate;
        }

        log.atInfo()
                .addKeyValue("url", url)
                .addKeyValue("newAnswers", answers.items().size())
                .log("SO: processed new answers");
        return latestDate;
    }

    /**
     * Запрашивает новые комментарии и отправляет уведомления для каждого.
     * При ошибке API возвращает {@code currentLatest} без изменений.
     *
     * @param url           URL подписки
     * @param questionId    идентификатор вопроса
     * @param questionTitle заголовок вопроса для форматирования
     * @param chatIds       подписчики
     * @param fromdate      граница выборки (Unix timestamp)
     * @param currentLatest текущая максимальная дата (после обработки ответов)
     * @return максимальная дата из новых комментариев, или {@code currentLatest} если нет
     */
    private OffsetDateTime processComments(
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

        if (comments == null || comments.items() == null || comments.items().isEmpty()) return currentLatest;

        OffsetDateTime latestDate = currentLatest;
        for (StackOverflowCommentResponse.CommentItem comment : comments.items()) {
            notificationSender.sendUpdate(LinkUpdate.builder()
                    .url(url)
                    .description(messageFormatter.formatStackOverflowComment(questionTitle, comment))
                    .tgChatIds(chatIds)
                    .build());
            OffsetDateTime commentDate = toOffsetDateTime(comment.creationDate());
            if (commentDate != null && commentDate.isAfter(latestDate)) latestDate = commentDate;
        }

        log.atInfo()
                .addKeyValue("url", url)
                .addKeyValue("newComments", comments.items().size())
                .log("SO: processed new comments");
        return latestDate;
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

    /**
     * Конвертирует Unix timestamp (секунды) в {@link OffsetDateTime} с UTC-зоной.
     *
     * @param epochSecond Unix timestamp в секундах; может быть {@code null}
     * @return дата-время в UTC, или {@code null} если входное значение {@code null}
     */
    private OffsetDateTime toOffsetDateTime(Long epochSecond) {
        if (epochSecond == null) return null;
        return Instant.ofEpochSecond(epochSecond).atOffset(ZoneOffset.UTC);
    }
}
