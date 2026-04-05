package backend.academy.linktracker.scrapper.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.properties.ApplicationProperties;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.util.GitHubUrlParser;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Тесты для {@link LinkUpdateScheduler} */
@ExtendWith(MockitoExtension.class)
public class LinkUpdateSchedulerTest {

    @Mock
    TrackedUrlRepository trackedUrlRepository;

    @Mock
    SubscriptionRepository subscriptionRepository;

    @Mock
    GitHubLinkChecker gitHubLinkChecker;

    @Mock
    StackOverflowLinkChecker stackOverflowLinkChecker;

    @Mock
    NotificationSender notificationSender;

    @Mock
    ApplicationProperties applicationProperties;

    @Mock
    ApplicationProperties.Scheduler scheduler;

    @InjectMocks
    LinkUpdateScheduler linkUpdateScheduler;

    private static final String GITHUB_URL = "https://github.com/user/repo";
    private static final String SO_URL = "https://stackoverflow.com/questions/12345/title";

    @BeforeEach
    void setUp() {
        when(applicationProperties.getScheduler()).thenReturn(scheduler);
        when(scheduler.getBatchSize()).thenReturn(100);
        when(scheduler.getThreadCount()).thenReturn(1);

        linkUpdateScheduler.initExecutor();
    }

    @AfterEach
    void tearDown() {
        linkUpdateScheduler.shutdownExecutor();
    }

    @Test
    void noUrls_neitherCheckerCalled() {
        when(trackedUrlRepository.countAllUrls()).thenReturn(0L);

        linkUpdateScheduler.checkUpdates();

        verify(gitHubLinkChecker, never()).check(any(), any());
        verify(stackOverflowLinkChecker, never()).check(any(), anyLong());
    }

    @Test
    void githubUrl_delegatesToGitHubChecker() {
        when(trackedUrlRepository.countAllUrls()).thenReturn(1L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(GITHUB_URL));

        linkUpdateScheduler.checkUpdates();

        verify(gitHubLinkChecker).check(any(), any(GitHubUrlParser.RepoCoordinates.class));
        verify(stackOverflowLinkChecker, never()).check(any(), anyLong());
    }

    @Test
    void stackoverflowUrl_delegatesToStackOverflowChecker() {
        when(trackedUrlRepository.countAllUrls()).thenReturn(1L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(SO_URL));

        linkUpdateScheduler.checkUpdates();

        verify(stackOverflowLinkChecker).check(any(), anyLong());
        verify(gitHubLinkChecker, never()).check(any(), any());
    }

    @Test
    void errorInOneUrl_otherUrlsStillProcessed() {
        when(trackedUrlRepository.countAllUrls()).thenReturn(2L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(GITHUB_URL, SO_URL));

        // GitHub чекер кидает исключение - SO чекер всё равно должен вызваться
        doThrow(new RuntimeException("GitHub down")).when(gitHubLinkChecker).check(any(), any());

        // Планировщик не должен пробросить исключение наружу
        linkUpdateScheduler.checkUpdates();

        verify(stackOverflowLinkChecker).check(any(), anyLong());
    }

    @Test
    void batchProcessing_multipleBatches_allUrlsProcessed() {
        when(trackedUrlRepository.countAllUrls()).thenReturn(3L);
        // Первый батч - 2 URL, второй - 1 URL
        when(scheduler.getBatchSize()).thenReturn(2);
        when(trackedUrlRepository.findAllUrlsPaged(2, 0))
                .thenReturn(List.of("https://github.com/a/a", "https://github.com/b/b"));
        when(trackedUrlRepository.findAllUrlsPaged(2, 2))
                .thenReturn(List.of("https://stackoverflow.com/questions/1/q"));

        linkUpdateScheduler.checkUpdates();

        // 2 GitHub + 1 SO = 3 вызова чекеров суммарно
        verify(gitHubLinkChecker, times(2)).check(any(), any());
        verify(stackOverflowLinkChecker, times(1)).check(any(), anyLong());
    }

    @Test
    void failedUrl_subscribersReceiveErrorNotification() {
        when(trackedUrlRepository.countAllUrls()).thenReturn(1L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(GITHUB_URL));

        // GitHub чекер падает - URL считается недоступным
        doThrow(new RuntimeException("timeout")).when(gitHubLinkChecker).check(any(), any());

        // Один подписчик
        when(subscriptionRepository.findAllByUrl(GITHUB_URL))
                .thenReturn(List.of(new backend.academy.linktracker.scrapper.model.Subscription(
                        1L,
                        42L,
                        new backend.academy.linktracker.scrapper.model.TrackedUrl(1L, GITHUB_URL, null),
                        List.of())));

        linkUpdateScheduler.checkUpdates();

        // Подписчик должен получить уведомление об ошибке
        ArgumentCaptor<LinkUpdate> captor = ArgumentCaptor.forClass(LinkUpdate.class);
        verify(notificationSender).sendUpdate(captor.capture());
        assertThat(captor.getValue().tgChatIds()).containsExactly(42L);
        assertThat(captor.getValue().description()).contains("Не удалось проверить");
    }

    @Test
    void parallelProcessing_allUrlsProcessedWithMultipleThreads() {
        // Настраиваем 2 потока
        linkUpdateScheduler.shutdownExecutor();
        when(scheduler.getThreadCount()).thenReturn(2);
        linkUpdateScheduler.initExecutor();

        when(trackedUrlRepository.countAllUrls()).thenReturn(4L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt()))
                .thenReturn(List.of(
                        "https://github.com/a/a",
                        "https://github.com/b/b",
                        "https://github.com/c/c",
                        "https://github.com/d/d"));

        linkUpdateScheduler.checkUpdates();

        // Все 4 URL должны быть обработаны независимо от количества потоков
        verify(gitHubLinkChecker, times(4)).check(any(), any());
    }

    @Test
    void parallelProcessing_errorInOneThread_otherThreadsContinue() {
        linkUpdateScheduler.shutdownExecutor();
        when(scheduler.getThreadCount()).thenReturn(2);
        linkUpdateScheduler.initExecutor();

        when(trackedUrlRepository.countAllUrls()).thenReturn(2L);
        when(trackedUrlRepository.findAllUrlsPaged(anyInt(), anyInt())).thenReturn(List.of(GITHUB_URL, SO_URL));

        // Первый чекер падает
        doThrow(new RuntimeException("API down")).when(gitHubLinkChecker).check(any(), any());

        linkUpdateScheduler.checkUpdates();

        // SO обработан несмотря на ошибку в параллельном потоке
        verify(stackOverflowLinkChecker, atLeastOnce()).check(any(), anyLong());
    }
}
