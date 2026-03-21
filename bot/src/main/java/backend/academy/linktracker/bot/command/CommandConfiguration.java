package backend.academy.linktracker.bot.command;

import backend.academy.linktracker.bot.statemachine.UserSessionManager;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
public class CommandConfiguration {

    @Bean
    public CommandDispatcher commandDispatcher(
            List<Command> commands,
            UnknownCommand unknownCommand,
            HelpCommand helpCommand,
            UserSessionManager sessionManager) {
        Map<String, Command> commandMap = commands.stream()
                .filter(c -> c.command() != null)
                .collect(Collectors.toMap(Command::command, Function.identity()));

        helpCommand.initHelpText(commands);

        log.atInfo().addKeyValue("commandCount", commandMap.size()).log("CommandDispatcher initialized");

        return new CommandDispatcher(commandMap, unknownCommand, sessionManager);
    }
}
