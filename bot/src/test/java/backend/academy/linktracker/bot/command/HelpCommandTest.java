package backend.academy.linktracker.bot.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.instancio.Select.field;

import com.pengrad.telegrambot.model.Chat;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import java.util.List;
import org.instancio.Instancio;
import org.junit.jupiter.api.Test;

/** Тесты для {@link HelpCommand} */
public class HelpCommandTest {

    private Update buildUpdate() {
        return Instancio.of(Update.class)
                .set(field(Message.class, "text"), "/help")
                .set(field(Chat.class, "id"), 1L)
                .create();
    }

    @Test
    void returnsMessageWithAllCommands() {
        // Создаём список всех команд (как делает CommandConfiguration)
        List<Command> commands = List.of(
                stubCommand("/start", "Начать работу с ботом"),
                stubCommand("/help", "Показать список команд"),
                stubCommand("/track", "Начать отслеживание ссылки"),
                stubCommand("/untrack", "Прекратить отслеживание ссылки"),
                stubCommand("/list", "Список отслеживаемых ссылок"));
        HelpCommand helpCommand = new HelpCommand();
        helpCommand.initHelpText(commands);

        String response = helpCommand.handle(buildUpdate());

        assertThat(response)
                .contains("/start")
                .contains("/help")
                .contains("/track")
                .contains("/untrack")
                .contains("/list");
    }

    @Test
    void handle_emptyCommandList_returnsNonEmptyMessage() {
        HelpCommand helpCommand = new HelpCommand();
        helpCommand.initHelpText(List.of());

        String response = helpCommand.handle(buildUpdate());

        assertThat(response).isNotBlank();
    }

    /** Создаёт анонимную реализацию Command для тестов */
    private Command stubCommand(String cmd, String desc) {
        return new Command() {
            @Override
            public String command() {
                return cmd;
            }

            @Override
            public String description() {
                return desc;
            }

            @Override
            public String handle(Update update) {
                return "";
            }
        };
    }
}
