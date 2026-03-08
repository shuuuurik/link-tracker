package backend.academy.linktracker.bot.controller;

import backend.academy.linktracker.bot.dto.LinkUpdate;
import backend.academy.linktracker.bot.telegram.TelegramUpdateHandler;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Slf4j
public class BotUpdateController {

    private final TelegramUpdateHandler handler;

    @PostMapping("/updates")
    public void receiveUpdate(@Valid @RequestBody LinkUpdate update) {
        log.atInfo()
                .addKeyValue("url", update.url())
                .addKeyValue("chatCount", update.tgChatIds().size())
                .log("Received link update");
        handler.sendLinkUpdate(update);
    }
}
