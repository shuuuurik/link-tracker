package backend.academy.linktracker.scrapper.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.academy.linktracker.scrapper.client.GitHubClient;
import backend.academy.linktracker.scrapper.client.GitHubIssueResponse;
import backend.academy.linktracker.scrapper.client.GitHubRepoResponse;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.util.GitHubUrlParser;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;

/** Тесты для {@link GitHubLinkChecker} */
@ExtendWith(MockitoExtension.class)
public class GitHubLinkCheckerTest {

    @Mock
    GitHubClient gitHubClient;

    @Mock
    TrackedUrlRepository trackedUrlRepository;

    @Mock
    SubscriptionRepository subscriptionRepository;

    @Mock
    NotificationSender notificationSender;

    @Mock
    UpdateMessageFormatter messageFormatter;

    @InjectMocks
    GitHubLinkChecker checker;

    private static final String URL = "https://github.com/user/repo";
    private static final GitHubUrlParser.RepoCoordinates COORDS = new GitHubUrlParser.RepoCoordinates("user", "repo");
    private static final OffsetDateTime PAST = OffsetDateTime.now().minusDays(1);
    private static final OffsetDateTime NOW = OffsetDateTime.now();

    /** Создаёт TrackedUrl с заданной датой (null = первый запуск) */
    private TrackedUrl trackedUrl(OffsetDateTime date) {
        return new TrackedUrl(1L, URL, date);
    }

    /** Создаёт подписку для чата */
    private Subscription subscription(long chatId) {
        return new Subscription(10L, chatId, trackedUrl(PAST), List.of());
    }

    @Test
    void firstRun_noKnownDate_initializesDateWithoutNotification() {
        // lastUpdatedAt == null => первый запуск
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(null)));
        when(gitHubClient.getRepository("user", "repo")).thenReturn(new GitHubRepoResponse(NOW, NOW));

        checker.check(URL, COORDS);

        verify(trackedUrlRepository).updateLastUpdated(URL, NOW);
        verify(notificationSender, never()).sendUpdate(any());
    }

    @Test
    void newIssueDetected_sendsNotificationWithFormattedMessage() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));

        var issue = new GitHubIssueResponse(
                1L, "Fix bug", "Description", NOW, NOW, new GitHubIssueResponse.GitHubUserResponse("alice"), null);
        when(gitHubClient.getIssues(anyString(), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(List.of(issue));
        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of(subscription(42L)));
        when(messageFormatter.formatGitHubIssue(issue)).thenReturn("Formatted issue message");

        checker.check(URL, COORDS);

        ArgumentCaptor<LinkUpdate> captor = ArgumentCaptor.forClass(LinkUpdate.class);
        verify(notificationSender).sendUpdate(captor.capture());
        assertThat(captor.getValue().description()).isEqualTo("Formatted issue message");
        assertThat(captor.getValue().tgChatIds()).containsExactly(42L);
    }

    @Test
    void multiplIssues_sendsOneNotificationPerIssue() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));

        var issue1 = new GitHubIssueResponse(
                1L, "Issue 1", null, NOW, NOW, new GitHubIssueResponse.GitHubUserResponse("alice"), null);
        var issue2 = new GitHubIssueResponse(
                2L,
                "PR 1",
                null,
                NOW.plusMinutes(1),
                NOW.plusMinutes(1),
                new GitHubIssueResponse.GitHubUserResponse("bob"),
                new Object());

        when(gitHubClient.getIssues(any(), any(), any(), any(), any(), any())).thenReturn(List.of(issue1, issue2));
        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of(subscription(1L)));
        when(messageFormatter.formatGitHubIssue(any())).thenReturn("msg");

        checker.check(URL, COORDS);

        // Два события => два уведомления
        verify(notificationSender, times(2)).sendUpdate(any());
    }

    @Test
    void noNewItems_noNotificationSent() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));
        when(gitHubClient.getIssues(any(), any(), any(), any(), any(), any())).thenReturn(List.of());

        checker.check(URL, COORDS);

        verify(notificationSender, never()).sendUpdate(any());
    }

    @Test
    void apiUnavailable_noExceptionPropagated_noNotification() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));
        when(gitHubClient.getIssues(any(), any(), any(), any(), any(), any()))
                .thenThrow(new ResourceAccessException("Connection refused"));

        // Ошибка должна быть поглощена внутри чекера, наружу не летит
        checker.check(URL, COORDS);

        verify(notificationSender, never()).sendUpdate(any());
    }

    @Test
    void latestDateUpdatedToMostRecentIssue() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));

        OffsetDateTime older = NOW;
        OffsetDateTime newer = NOW.plusHours(1);

        var issue1 = new GitHubIssueResponse(
                1L, "A", null, older, older, new GitHubIssueResponse.GitHubUserResponse("x"), null);
        var issue2 = new GitHubIssueResponse(
                2L, "B", null, newer, newer, new GitHubIssueResponse.GitHubUserResponse("y"), null);

        when(gitHubClient.getIssues(any(), any(), any(), any(), any(), any())).thenReturn(List.of(issue1, issue2));
        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of(subscription(1L)));
        when(messageFormatter.formatGitHubIssue(any())).thenReturn("msg");

        checker.check(URL, COORDS);

        // Дата должна обновиться до самого нового события
        verify(trackedUrlRepository).updateLastUpdated(URL, newer);
    }

    @Test
    void noChatSubscribers_noNotificationSent() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));
        when(gitHubClient.getIssues(any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of(new GitHubIssueResponse(
                        1L, "Issue", null, NOW, NOW, new GitHubIssueResponse.GitHubUserResponse("x"), null)));
        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of());

        checker.check(URL, COORDS);

        verify(notificationSender, never()).sendUpdate(any());
    }

    @Test
    void multipleSubscribers_allReceiveNotification() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));

        var issue = new GitHubIssueResponse(
                1L, "Fix bug", "Desc", NOW, NOW, new GitHubIssueResponse.GitHubUserResponse("alice"), null);
        when(gitHubClient.getIssues(any(), any(), any(), any(), any(), any())).thenReturn(List.of(issue));
        // Два чата подписаны на один URL
        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of(subscription(1L), subscription(2L)));
        when(messageFormatter.formatGitHubIssue(any())).thenReturn("msg");

        checker.check(URL, COORDS);

        ArgumentCaptor<LinkUpdate> captor = ArgumentCaptor.forClass(LinkUpdate.class);
        verify(notificationSender).sendUpdate(captor.capture());
        // Оба chat ID должны быть в одном уведомлении
        assertThat(captor.getValue().tgChatIds()).containsExactlyInAnyOrder(1L, 2L);
    }

    @Test
    void onlySubscribedChatsReceiveNotification() {
        when(trackedUrlRepository.findByUrl(URL)).thenReturn(Optional.of(trackedUrl(PAST)));

        var issue = new GitHubIssueResponse(
                1L, "Fix bug", "Desc", NOW, NOW, new GitHubIssueResponse.GitHubUserResponse("alice"), null);
        when(gitHubClient.getIssues(any(), any(), any(), any(), any(), any())).thenReturn(List.of(issue));
        // Только чат 1 подписан - чат 3 не должен получить уведомление
        when(subscriptionRepository.findAllByUrl(URL)).thenReturn(List.of(subscription(1L)));
        when(messageFormatter.formatGitHubIssue(any())).thenReturn("msg");

        checker.check(URL, COORDS);

        ArgumentCaptor<LinkUpdate> captor = ArgumentCaptor.forClass(LinkUpdate.class);
        verify(notificationSender).sendUpdate(captor.capture());
        assertThat(captor.getValue().tgChatIds()).containsExactly(1L);
        assertThat(captor.getValue().tgChatIds()).doesNotContain(3L);
    }
}
