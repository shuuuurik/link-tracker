package backend.academy.linktracker.bot.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.instancio.Select.field;

import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.instancio.Instancio;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class CommandDispatcherTest {

    private static CommandDispatcher dispatcher;

    @BeforeAll
    static void setUp() {
        final StartCommand startCommand = new StartCommand();
        final HelpCommand helpCommand = new HelpCommand();
        final UnknownCommand unknownCommand = new UnknownCommand();

        final List<Command> commands = List.of(startCommand, helpCommand, unknownCommand);
        helpCommand.initHelpText(commands);

        dispatcher = new CommandDispatcher(
                commands.stream()
                        .filter(c -> c.command() != null)
                        .collect(Collectors.toMap(Command::command, Function.identity())),
                unknownCommand);
    }

    @Test
    void startCommand_returnsWelcomeMessage() {
        final Update update = buildUpdate("/start");
        final String response = dispatcher.dispatch(update);
        assertThat(response).contains("Добро пожаловать");
    }

    @Test
    void helpCommand_returnsCommandList() {
        final Update update = buildUpdate("/help");
        final String response = dispatcher.dispatch(update);
        assertThat(response).contains("/start").contains("/help");
    }

    @Test
    void unknownCommand_returnsErrorMessage() {
        final Update update = buildUpdate("/unknown");
        final String response = dispatcher.dispatch(update);
        assertThat(response).contains("Неизвестная команда");
    }

    private Update buildUpdate(String text) {
        return Instancio.of(Update.class)
                .set(field(Message.class, "text"), text)
                .create();
    }
}
