package backend.academy.linktracker.bot.command;

import com.pengrad.telegrambot.model.Update;
import org.springframework.stereotype.Component;

@Component
public class UnknownCommand implements Command {
    @Override
    public String command() {
        return null;
    }

    @Override
    public String description() {
        return "";
    }

    @Override
    public String handle(Update update) {
        return "Неизвестная команда. Воспользуйтесь /help, чтобы посмотреть список доступных команд.";
    }
}
