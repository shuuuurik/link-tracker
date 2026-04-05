package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.properties.ApplicationProperties;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.util.GitHubUrlParser;
import backend.academy.linktracker.scrapper.util.StackOverflowUrlParser;
import java.util.ArrayList;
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
    private final SubscriptionRepository subscriptionRepository;
    private final GitHubLinkChecker gitHubLinkChecker;
    private final StackOverflowLinkChecker stackOverflowLinkChecker;
    private final NotificationSender notificationSender;
    private final ApplicationProperties applicationProperties;

    /**
     * Точка входа планировщика. Запускается с интервалом из конфигурации.
     * Итерирует по всем отслеживаемым URL пакетами размером {@code batchSize},
     * обрабатывает каждый URL независимо: ошибка одного не останавливает остальные.
     * Неудачные URL собираются и их подписчики получают уведомление об ошибке.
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

            List<String> failedUrls = processBatch(batch);
            if (!failedUrls.isEmpty()) {
                notifyAboutFailedUrls(failedUrls);
            }

            offset += batchSize;
        }

        log.atInfo().log("Scheduled link update check finished");
    }

    /**
     * Обрабатывает один батч URL. Ошибки изолированы: падение одного URL
     * не прерывает обработку остальных. Возвращает список URL, обработка которых завершилась ошибкой.
     *
     * @param batch список URL для обработки
     * @return список URL, при обработке которых произошла ошибка
     */
    private List<String> processBatch(List<String> batch) {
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
