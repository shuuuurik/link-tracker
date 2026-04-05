package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.properties.ApplicationProperties;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.util.GitHubUrlParser;
import backend.academy.linktracker.scrapper.util.ListPartitioner;
import backend.academy.linktracker.scrapper.util.StackOverflowUrlParser;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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

    private final TrackedUrlRepository trackedUrlRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final GitHubLinkChecker gitHubLinkChecker;
    private final StackOverflowLinkChecker stackOverflowLinkChecker;
    private final NotificationSender notificationSender;
    private final ApplicationProperties applicationProperties;

    private ExecutorService executor;

    @PostConstruct
    void initExecutor() {
        final int threadCount = applicationProperties.getScheduler().getThreadCount();
        executor = Executors.newFixedThreadPool(threadCount, r -> {
            Thread t = new Thread(r);
            t.setName("link-checker-%d".formatted(t.threadId()));
            t.setDaemon(true);
            return t;
        });
        log.info("Link checker thread pool initialized with {} threads", threadCount);
    }

    @PreDestroy
    void shutdownExecutor() {
        if (executor != null) {
            executor.shutdown();
            log.info("Link checker thread pool shut down");
        }
    }

    /**
     * Точка входа планировщика. Запускается с интервалом из конфигурации.
     * Итерирует по всем отслеживаемым URL пакетами размером {@code batchSize},
     * обрабатывает каждый URL независимо: ошибка одного не останавливает остальные.
     * Каждый батч обрабатывается параллельно в {@code threadCount} потоков.
     * Неудачные URL собираются и их подписчики получают уведомление об ошибке.
     */
    @Scheduled(fixedRateString = "#{@applicationProperties.scheduler.interval.toMillis()}")
    public void checkUpdates() {
        int batchSize = applicationProperties.getScheduler().getBatchSize();
        int threadCount = applicationProperties.getScheduler().getThreadCount();

        log.atInfo()
                .addKeyValue("batchSize", batchSize)
                .addKeyValue("threadCount", threadCount)
                .log("Starting scheduled link update check");

        long total = trackedUrlRepository.countAllUrls();
        int offset = 0;

        while (offset < total) {
            List<String> batch = trackedUrlRepository.findAllUrlsPaged(batchSize, offset);
            if (batch.isEmpty()) break;

            List<String> failedUrls = processBatchParallel(batch, threadCount);
            if (!failedUrls.isEmpty()) {
                notifyAboutFailedUrls(failedUrls);
            }

            offset += batchSize;
        }

        log.atInfo().log("Scheduled link update check finished");
    }

    private List<String> processBatchParallel(List<String> batch, int threadCount) {
        // Батч делится на threadCount подсписков
        List<List<String>> partitions = ListPartitioner.partition(batch, threadCount);

        // Каждый подсписок - отдельная задача для пула потоков
        List<Callable<List<String>>> tasks = partitions.stream()
                .map(part -> (Callable<List<String>>) () -> processUrlSublist(part))
                .toList();

        List<String> allFailed = new ArrayList<>();

        try {
            List<Future<List<String>>> futures = executor.invokeAll(tasks);

            // Сбор результатов из всех потоков
            for (Future<List<String>> future : futures) {
                try {
                    allFailed.addAll(future.get());
                } catch (ExecutionException e) {
                    // Сюда не должны попасть - processUrlSublist сам перехватывает все исключения
                    log.atError()
                            .addKeyValue("error", e.getCause().getMessage())
                            .log("Unexpected error in batch processing thread");
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.atWarn().log("Batch processing interrupted");
        }

        return allFailed;
    }

    /**
     * Обрабатывает один подсписок URL последовательно в рамках одного потока.
     * Ошибки каждого URL перехватываются и изолируются - падение одного URL
     * не прерывает обработку остальных в том же подсписке.
     *
     * @param batch список URL для обработки
     * @return список URL, при обработке которых произошла ошибка
     */
    private List<String> processUrlSublist(List<String> batch) {
        List<String> failedUrls = new ArrayList<>();

        for (String url : batch) {
            try {
                checkUrl(url);
            } catch (RestClientException e) {
                log.atWarn()
                        .addKeyValue("url", url)
                        .addKeyValue("error", e.getMessage())
                        .log("External API call failed, skipping url");
                failedUrls.add(url);
            } catch (Exception e) {
                log.atError()
                        .addKeyValue("url", url)
                        .addKeyValue("error", e.getMessage())
                        .log("Unexpected error while checking url");
                failedUrls.add(url);
            }
        }

        return failedUrls;
    }

    /**
     * Определяет тип URL и направляет его на соответствующий обработчик.
     * Если URL не распознан как GitHub или StackOverflow - молча пропускается.
     *
     * @param url URL для проверки
     */
    private void checkUrl(String url) {
        GitHubUrlParser.parse(url)
                .ifPresentOrElse(coords -> gitHubLinkChecker.check(url, coords), () -> StackOverflowUrlParser.parse(url)
                        .ifPresent(questionId -> stackOverflowLinkChecker.check(url, questionId)));
    }

    /**
     * Отправляет уведомление подписчикам каждого недоступного URL.
     * Каждый чат получает отдельное сообщение на каждую упавшую ссылку.
     *
     * @param failedUrls список URL, которые не удалось проверить
     */
    private void notifyAboutFailedUrls(List<String> failedUrls) {
        for (String url : failedUrls) {
            List<Long> chatIds = subscriptionRepository.findAllByUrl(url).stream()
                    .map(Subscription::chatId)
                    .toList();

            if (chatIds.isEmpty()) continue;

            try {
                notificationSender.sendUpdate(LinkUpdate.builder()
                        .url(url)
                        .description("Не удалось проверить ссылку: " + url + System.lineSeparator()
                                + "Сервис временно недоступен. Попробуем снова позже.")
                        .tgChatIds(chatIds)
                        .build());
            } catch (Exception e) {
                log.atError()
                        .addKeyValue("url", url)
                        .addKeyValue("error", e.getMessage())
                        .log("Failed to send error notification");
            }
        }
    }
}
