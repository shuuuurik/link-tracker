package backend.academy.linktracker.scrapper.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;

/** Тесты для {@link StackOverflowLinkChecker} */
@ExtendWith(MockitoExtension.class)
public class StackOverflowLinkCheckerTest {

    @Mock
    StackOverflowClient stackOverflowClient;

    @Mock
    StackoverflowProperties stackoverflowProperties;

    @Mock
    TrackedUrlRepository trackedUrlRepository;

    @Mock
    SubscriptionRepository subscriptionRepository;

    @Mock
    NotificationSender notificationSender;

    @Mock
    UpdateMessageFormatter messageFormatter;

    @InjectMocks
    StackOverflowLinkChecker checker;

    private static final String URL = "https://stackoverflow.com/questions/12345/title";
    private static final long QUESTION_ID = 12345L;
    private static final OffsetDateTime PAST = OffsetDateTime.now().minusDays(1);
    private static final OffsetDateTime NOW = OffsetDateTime.now();
    // SO API возвращает Unix timestamp
    private static final long NOW_EPOCH = NOW.toEpochSecond();

    @BeforeEach
    void stubProperties() {
        lenient().when(stackoverflowProperties.getKey()).thenReturn("key");
        lenient().when(stackoverflowProperties.getAccessToken()).thenReturn("token");
    }

    private StackOverflowResponse questionResponse(String title) {
        return new StackOverflowResponse(List.of(new StackOverflowResponse.QuestionResponse(QUESTION_ID, title, PAST)));
    }

    /** Создаёт TrackedUrl с заданной датой (null = первый запуск) */
    private TrackedUrl trackedUrl(OffsetDateTime date) {
        return new TrackedUrl(1L, URL, date);
    }

    /** Создаёт подписку для чата */
    private Subscription subscription(long chatId) {
        return new Subscription(10L, chatId, trackedUrl(PAST), List.of());
    }

    @Test
    void firstRun_initializesDateWithoutNotification() {
        // lastUpdatedAt == null => первый запуск
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(null)));
        when(stackOverflowClient.getQuestion(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(questionResponse("Question title"));

        checker.check(URL, QUESTION_ID);

        verify(trackedUrlRepository).updateLastUpdated(anyString(), any());
        verify(notificationSender, never()).sendUpdate(any());
    }

    @Test
    void newAnswer_sendsNotificationWithQuestionTitle() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));
        when(stackOverflowClient.getQuestion(any(), any(), any(), any())).thenReturn(questionResponse("How to sort?"));

        var owner = new StackOverflowAnswerResponse.AnswerItem.Owner("Alice");
        var answer = new StackOverflowAnswerResponse.AnswerItem(1L, "Answer body", NOW_EPOCH, owner);
        when(stackOverflowClient.getAnswers(any(), any(), any(), any(), any(), any(), anyLong()))
                .thenReturn(new StackOverflowAnswerResponse(List.of(answer)));
        when(stackOverflowClient.getComments(any(), any(), any(), any(), any(), any(), anyLong()))
                .thenReturn(new StackOverflowCommentResponse(List.of()));
        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of(subscription(42L)));
        when(messageFormatter.formatStackOverflowAnswer(anyString(), any())).thenReturn("Answer notification");

        checker.check(URL, QUESTION_ID);

        ArgumentCaptor<LinkUpdate> captor = ArgumentCaptor.forClass(LinkUpdate.class);
        verify(notificationSender).sendUpdate(captor.capture());
        assertThat(captor.getValue().description()).isEqualTo("Answer notification");
    }

    @Test
    void newComment_sendsNotification() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));
        when(stackOverflowClient.getQuestion(any(), any(), any(), any())).thenReturn(questionResponse("Question"));
        when(stackOverflowClient.getAnswers(any(), any(), any(), any(), any(), any(), anyLong()))
                .thenReturn(new StackOverflowAnswerResponse(List.of()));

        var owner = new StackOverflowCommentResponse.CommentItem.Owner("Bob");
        var comment = new StackOverflowCommentResponse.CommentItem(2L, "Comment body", NOW_EPOCH, owner);
        when(stackOverflowClient.getComments(any(), any(), any(), any(), any(), any(), anyLong()))
                .thenReturn(new StackOverflowCommentResponse(List.of(comment)));
        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of(subscription(1L)));
        when(messageFormatter.formatStackOverflowComment(anyString(), any())).thenReturn("Comment notification");

        checker.check(URL, QUESTION_ID);

        verify(notificationSender).sendUpdate(any());
    }

    @Test
    void answersAndComments_sendsOneNotificationEach() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));
        when(stackOverflowClient.getQuestion(any(), any(), any(), any())).thenReturn(questionResponse("Q"));

        var answer = new StackOverflowAnswerResponse.AnswerItem(
                1L, "A", NOW_EPOCH, new StackOverflowAnswerResponse.AnswerItem.Owner("x"));
        when(stackOverflowClient.getAnswers(any(), any(), any(), any(), any(), any(), anyLong()))
                .thenReturn(new StackOverflowAnswerResponse(List.of(answer)));

        var comment = new StackOverflowCommentResponse.CommentItem(
                2L, "C", NOW_EPOCH, new StackOverflowCommentResponse.CommentItem.Owner("y"));
        when(stackOverflowClient.getComments(any(), any(), any(), any(), any(), any(), anyLong()))
                .thenReturn(new StackOverflowCommentResponse(List.of(comment)));

        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of(subscription(1L)));
        when(messageFormatter.formatStackOverflowAnswer(any(), any())).thenReturn("answer msg");
        when(messageFormatter.formatStackOverflowComment(any(), any())).thenReturn("comment msg");

        checker.check(URL, QUESTION_ID);

        // 1 ответ + 1 комментарий => 2 уведомления
        verify(notificationSender, times(2)).sendUpdate(any());
    }

    @Test
    void answersApiUnavailable_commentsStillProcessed() {
        // Ответы недоступны - комментарии всё равно должны обработаться
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));
        when(stackOverflowClient.getQuestion(any(), any(), any(), any())).thenReturn(questionResponse("Q"));
        when(stackOverflowClient.getAnswers(any(), any(), any(), any(), any(), any(), anyLong()))
                .thenThrow(new ResourceAccessException("timeout"));

        var comment = new StackOverflowCommentResponse.CommentItem(
                1L, "C", NOW_EPOCH, new StackOverflowCommentResponse.CommentItem.Owner("z"));
        when(stackOverflowClient.getComments(any(), any(), any(), any(), any(), any(), anyLong()))
                .thenReturn(new StackOverflowCommentResponse(List.of(comment)));
        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of(subscription(1L)));
        when(messageFormatter.formatStackOverflowComment(any(), any())).thenReturn("msg");

        checker.check(URL, QUESTION_ID);

        // Несмотря на ошибку ответов, комментарий всё равно дошёл
        verify(notificationSender).sendUpdate(any());
    }

    @Test
    void questionApiUnavailable_nothingProcessed() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));
        when(stackOverflowClient.getQuestion(any(), any(), any(), any()))
                .thenThrow(new ResourceAccessException("timeout"));

        checker.check(URL, QUESTION_ID);

        verify(notificationSender, never()).sendUpdate(any());
    }

    @Test
    void latestDateUpdatedToMaxAcrossAnswersAndComments() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));
        when(stackOverflowClient.getQuestion(any(), any(), any(), any())).thenReturn(questionResponse("Q"));

        long answerEpoch = NOW.toEpochSecond();
        long commentEpoch = NOW.plusHours(2).toEpochSecond();
        OffsetDateTime expectedLatest = Instant.ofEpochSecond(commentEpoch).atOffset(ZoneOffset.UTC);

        var answer = new StackOverflowAnswerResponse.AnswerItem(
                1L, "A", answerEpoch, new StackOverflowAnswerResponse.AnswerItem.Owner("x"));
        when(stackOverflowClient.getAnswers(any(), any(), any(), any(), any(), any(), anyLong()))
                .thenReturn(new StackOverflowAnswerResponse(List.of(answer)));

        var comment = new StackOverflowCommentResponse.CommentItem(
                2L, "C", commentEpoch, new StackOverflowCommentResponse.CommentItem.Owner("y"));
        when(stackOverflowClient.getComments(any(), any(), any(), any(), any(), any(), anyLong()))
                .thenReturn(new StackOverflowCommentResponse(List.of(comment)));

        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of(subscription(1L)));
        when(messageFormatter.formatStackOverflowAnswer(any(), any())).thenReturn("a");
        when(messageFormatter.formatStackOverflowComment(any(), any())).thenReturn("c");

        checker.check(URL, QUESTION_ID);

        // Дата должна обновиться до самого позднего события (комментарий позже ответа)
        verify(trackedUrlRepository).updateLastUpdated(URL, expectedLatest);
    }
}
