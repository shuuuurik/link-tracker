package backend.academy.linktracker.bot.command;

import backend.academy.linktracker.bot.client.ScrapperClient;
import com.pengrad.telegrambot.model.Update;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Команда {@code /start} - приветствие и регистрация чата в Scrapper */
@Component
@Slf4j
@RequiredArgsConstructor
public class StartCommand implements Command {

    private final ScrapperClient scrapperClient;

    @Override
    public String command() {
        return "/start";
    }

    @Override
    public String description() {
        return "Начало работы";
    }

    /** Регистрирует чат в Scrapper и возвращает приветственное сообщение */
    @Override
    public String handle(Update update) {
        long chatId = update.message().chat().id();

        try {
            scrapperClient.registerChat(chatId);
            log.atInfo().addKeyValue("chatId", chatId).log("Chat registered via /start");
        } catch (Exception e) {
            log.atDebug()
                    .addKeyValue("chatId", chatId)
                    .addKeyValue("error", e.getMessage())
                    .log("Chat registration skipped (likely already registered)");
        }

        String name = update.message().from().firstName();
        return "Добро пожаловать, " + name + "! Используйте /help, чтобы посмотреть доступные команды.";
    }
}
