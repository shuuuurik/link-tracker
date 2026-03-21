package backend.academy.linktracker.bot.telegram;

import backend.academy.linktracker.bot.command.Command;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.model.BotCommand;
import com.pengrad.telegrambot.request.SetMyCommands;
import com.pengrad.telegrambot.response.BaseResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
@Slf4j
@RequiredArgsConstructor
public class TelegramBotRunner {

    private final TelegramBot telegramBot;
    private final TelegramUpdateHandler telegramUpdateHandler;
    private final List<Command> commands;

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        registerCommands();
        telegramBot.setUpdatesListener(
                updates -> {
                    updates.forEach(telegramUpdateHandler::process);
                    return UpdatesListener.CONFIRMED_UPDATES_ALL;
                },
                e -> log.atError().addKeyValue("error", e.getMessage()).log("Updates listener error"));
    }

    private void registerCommands() {
        final BotCommand[] botCommands = commands.stream()
                .filter(c -> c.command() != null)
                .map(c -> new BotCommand(c.command(), c.description()))
                .toArray(BotCommand[]::new);

        final BaseResponse response = telegramBot.execute(new SetMyCommands(botCommands));
        log.atInfo().addKeyValue("ok", response.isOk()).log("SetMyCommands result");
    }
}
