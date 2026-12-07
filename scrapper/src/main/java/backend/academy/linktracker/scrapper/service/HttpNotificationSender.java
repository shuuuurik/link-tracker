package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.client.BotClient;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Реализация NotificationSender через HTTP REST.
 * BotClient делает POST /updates в сервис bot.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class HttpNotificationSender implements NotificationSender {

    private final BotClient botClient;

    @Override
    public void sendUpdate(LinkUpdate update) {
        try {
            botClient.sendUpdate(update);
            log.atInfo()
                    .addKeyValue("url", update.url())
                    .addKeyValue("chatCount", update.tgChatIds().size())
                    .log("Notification sent via HTTP");
        } catch (Exception e) {
            log.atError()
                    .addKeyValue("url", update.url())
                    .addKeyValue("error", e.getMessage())
                    .log("Failed to send notification via HTTP");
            throw e;
        }
    }
}
