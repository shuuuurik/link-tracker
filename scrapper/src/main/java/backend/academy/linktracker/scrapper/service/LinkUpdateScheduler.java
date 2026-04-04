package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.properties.ApplicationProperties;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.util.GitHubUrlParser;
import backend.academy.linktracker.scrapper.util.StackOverflowUrlParser;
import java.util.List;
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
    private final GitHubLinkChecker gitHubLinkChecker;
    private final StackOverflowLinkChecker stackOverflowLinkChecker;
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
                .ifPresentOrElse(coords -> gitHubLinkChecker.check(url, coords), () -> StackOverflowUrlParser.parse(url)
                        .ifPresent(questionId -> stackOverflowLinkChecker.check(url, questionId)));
    }
}
