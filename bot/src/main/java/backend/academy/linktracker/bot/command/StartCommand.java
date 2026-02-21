package backend.academy.linktracker.bot.command;

import com.pengrad.telegrambot.model.Update;
import org.springframework.stereotype.Component;

@Component
public class StartCommand implements Command {

    @Override
    public String command() {
        return "/start";
    }

    @Override
    public String description() {
        return "Начало работы";
    }

    @Override
    public String handle(Update update) {
        String name = update.message().from().firstName();
        return "Добро пожаловать, " + name + "! Используйте /help, чтобы посмотреть доступные команды.";
    }
}
