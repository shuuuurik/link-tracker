package backend.academy.linktracker.bot.command;

import com.pengrad.telegrambot.model.Update;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
public class CommandDispatcher {

    private final Map<String, Command> commandMap;
    private final UnknownCommand unknownCommand;

    public String dispatch(Update update) {
        final String commandKey = update.message() != null ? update.message().text() : "";

        log.atInfo().addKeyValue("command", commandKey).log("Dispatching command");

        return commandMap.getOrDefault(commandKey, unknownCommand).handle(update);
    }
}
