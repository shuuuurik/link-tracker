package backend.academy.linktracker.scrapper.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Тесты для {@link LinkUpdateScheduler} */
@ExtendWith(MockitoExtension.class)
public class LinkUpdateSchedulerTest {

    @Mock
    SubscriptionRepository subscriptionRepository;

    @Mock
    TrackedUrlRepository trackedUrlRepository;

    @Mock
    GitHubClient gitHubClient;

    @Mock
    StackOverflowClient stackOverflowClient;

    @Mock
    BotClient botClient;

    @Mock
    StackoverflowProperties stackoverflowProperties;

    LinkUpdateScheduler scheduler;

    private static final String GITHUB_URL = "https://github.com/user/repo";
    private static final String SO_URL = "https://stackoverflow.com/questions/12345/title";
    private static final OffsetDateTime NOW = OffsetDateTime.now();
    private static final OffsetDateTime PAST = NOW.minusDays(1);

    @BeforeEach
    void setUp() {
        scheduler = new LinkUpdateScheduler(
                subscriptionRepository,
                trackedUrlRepository,
                gitHubClient,
                stackOverflowClient,
                stackoverflowProperties,
                botClient);
        lenient().when(stackoverflowProperties.getKey()).thenReturn("test-key");
        lenient().when(stackoverflowProperties.getAccessToken()).thenReturn("test-token");
    }

    /** Создаёт TrackedUrl с заданной датой (null = первый запуск) */
    private TrackedUrl trackedUrl(String url, OffsetDateTime date) {
        return new TrackedUrl(1L, url, date);
    }

    /** Создаёт подписку для чата */
    private Subscription subscription(long chatId, String url, OffsetDateTime date) {
        return new Subscription(10L, chatId, trackedUrl(url, date), List.of());
    }

    @Test
    void checkUpdates_firstRun_storesDateWithoutNotifying() {
        when(trackedUrlRepository.countAllUrls()).thenReturn(1L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(GITHUB_URL));
        when(trackedUrlRepository.findByUrl(GITHUB_URL))
                .thenReturn(Optional.of(trackedUrl(GITHUB_URL, null))); // lastUpdatedAt == null
        when(gitHubClient.getRepository("user", "repo")).thenReturn(new GitHubRepoResponse(NOW, NOW));

        scheduler.checkUpdates();

        verify(trackedUrlRepository).updateLastUpdated(GITHUB_URL, NOW);
        verifyNoInteractions(botClient);
    }

    @Test
    void checkUpdates_noUpdate_doesNotNotify() {
        when(trackedUrlRepository.countAllUrls()).thenReturn(1L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(GITHUB_URL));
        when(trackedUrlRepository.findByUrl(GITHUB_URL)).thenReturn(Optional.of(trackedUrl(GITHUB_URL, PAST)));
        when(gitHubClient.getRepository("user", "repo")).thenReturn(new GitHubRepoResponse(PAST, PAST));

        scheduler.checkUpdates();

        verifyNoInteractions(botClient);
        verify(trackedUrlRepository, never()).updateLastUpdated(anyString(), any());
    }

    @Test
    void checkUpdates_updateDetected_notifiesAllSubscribers() {
        // Два чата подписаны на один URL
        when(trackedUrlRepository.countAllUrls()).thenReturn(1L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(GITHUB_URL));
        when(trackedUrlRepository.findByUrl(GITHUB_URL)).thenReturn(Optional.of(trackedUrl(GITHUB_URL, PAST)));
        when(gitHubClient.getRepository("user", "repo")).thenReturn(new GitHubRepoResponse(NOW, NOW));
        when(subscriptionRepository.findAllByUrl(GITHUB_URL))
                .thenReturn(List.of(subscription(1L, GITHUB_URL, PAST), subscription(2L, GITHUB_URL, PAST)));

        scheduler.checkUpdates();

        // Один запрос в Bot со списком обоих чатов
        ArgumentCaptor<LinkUpdate> captor = ArgumentCaptor.forClass(LinkUpdate.class);
        verify(botClient, times(1)).sendUpdate(captor.capture());
        assertThat(captor.getValue().tgChatIds()).containsExactlyInAnyOrder(1L, 2L);
    }

    @Test
    void checkUpdates_updateDetected_onlySubscribedChatsInList() {
        // Чат 3 существует, но не подписан на GITHUB_URL — его не должно быть в уведомлении
        when(trackedUrlRepository.countAllUrls()).thenReturn(1L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(GITHUB_URL));
        when(trackedUrlRepository.findByUrl(GITHUB_URL)).thenReturn(Optional.of(trackedUrl(GITHUB_URL, PAST)));
        when(gitHubClient.getRepository("user", "repo")).thenReturn(new GitHubRepoResponse(NOW, NOW));
        when(subscriptionRepository.findAllByUrl(GITHUB_URL))
                .thenReturn(List.of(subscription(1L, GITHUB_URL, PAST))); // только чат 1

        scheduler.checkUpdates();

        ArgumentCaptor<LinkUpdate> captor = ArgumentCaptor.forClass(LinkUpdate.class);
        verify(botClient).sendUpdate(captor.capture());
        assertThat(captor.getValue().tgChatIds()).containsExactly(1L).doesNotContain(3L);
    }

    @Test
    void checkUpdates_apiError_continuesWithOtherUrls() {
        String otherUrl = "https://github.com/other/repo";
        when(trackedUrlRepository.countAllUrls()).thenReturn(2L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(GITHUB_URL, otherUrl));

        // GITHUB_URL падает с ошибкой
        when(gitHubClient.getRepository("user", "repo")).thenThrow(new RuntimeException("Connection refused"));

        // otherUrl обрабатывается успешно
        when(trackedUrlRepository.findByUrl(otherUrl)).thenReturn(Optional.of(trackedUrl(otherUrl, PAST)));
        when(gitHubClient.getRepository("other", "repo")).thenReturn(new GitHubRepoResponse(NOW, NOW));
        when(subscriptionRepository.findAllByUrl(otherUrl)).thenReturn(List.of(subscription(1L, otherUrl, PAST)));

        // Планировщик не падает, второй URL обработан
        scheduler.checkUpdates();

        verify(botClient, times(1)).sendUpdate(any());
    }

    @Test
    void checkUpdates_noUrls_noApiCalls() {
        when(trackedUrlRepository.countAllUrls()).thenReturn(0L);

        scheduler.checkUpdates();

        verifyNoInteractions(gitHubClient, stackOverflowClient, botClient);
    }

    @Test
    void checkUpdates_stackOverflowUrl_notifiesOnUpdate() {
        when(trackedUrlRepository.countAllUrls()).thenReturn(1L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(SO_URL));
        when(trackedUrlRepository.findByUrl(SO_URL)).thenReturn(Optional.of(trackedUrl(SO_URL, PAST)));
        when(stackOverflowClient.getQuestion(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new StackOverflowResponse(
                        List.of(new StackOverflowResponse.QuestionResponse(12345L, "Question", NOW))));
        when(subscriptionRepository.findAllByUrl(SO_URL)).thenReturn(List.of(subscription(1L, SO_URL, PAST)));

        scheduler.checkUpdates();

        verify(botClient).sendUpdate(any());
    }
}
