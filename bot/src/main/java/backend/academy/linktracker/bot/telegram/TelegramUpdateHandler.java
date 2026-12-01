package backend.academy.linktracker.bot.telegram;

import backend.academy.linktracker.bot.command.CommandDispatcher;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.SendResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class TelegramUpdateHandler {

    private final TelegramBot telegramBot;
    private final CommandDispatcher dispatcher;

    public void process(Update update) {
        if (update.message() == null) return;

        final long chatId = update.message().chat().id();
        final String responseText = dispatcher.dispatch(update);

        final SendResponse response = telegramBot.execute(new SendMessage(chatId, responseText));
        if (!response.isOk()) {
            log.atError()
                    .addKeyValue("chatId", chatId)
                    .addKeyValue("errorCode", response.errorCode())
                    .addKeyValue("description", response.description())
                    .log("Failed to send message");
        }
    }
}
