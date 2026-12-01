package backend.academy.linktracker.bot.command;

import com.pengrad.telegrambot.model.Update;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class HelpCommand implements Command {

    private String helpText = "";

    public void initHelpText(List<Command> commands) {
        this.helpText = commands.stream()
                .filter(c -> c.command() != null)
                .map(c -> c.command() + " — " + c.description())
                .collect(Collectors.joining(System.lineSeparator(), "Доступные команды:" + System.lineSeparator(), ""));
    }

    @Override
    public String command() {
        return "/help";
    }

    @Override
    public String description() {
        return "Список доступных команд";
    }

    @Override
    public String handle(Update update) {
        return helpText;
    }
}
