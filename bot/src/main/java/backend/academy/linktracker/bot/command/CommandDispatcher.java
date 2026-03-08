package backend.academy.linktracker.bot.command;

import backend.academy.linktracker.bot.statemachine.UserSession;
import backend.academy.linktracker.bot.statemachine.UserSessionManager;
import backend.academy.linktracker.bot.statemachine.UserState;
import com.pengrad.telegrambot.model.Update;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Маршрутизатор входящих обновлений от Telegram.
 * Определяет, нужно ли продолжить активный диалог или начать обработку новой команды
 */
@Slf4j
@RequiredArgsConstructor
public class CommandDispatcher {

    /** Команды, которые не прерывают текущий диалог */
    private static final Set<String> DIALOGUE_PASSTHROUGH = Set.of("/cancel", "/skip");

    private final Map<String, Command> commandMap;
    private final UnknownCommand unknownCommand;
    private final UserSessionManager sessionManager;

    /**
     * Маршрутизирует входящее обновление к нужному обработчику.
     *
     * @param update входящее обновление от Telegram
     * @return текст ответа пользователю
     */
    public String dispatch(Update update) {
        if (update.message() == null) return "";

        final long chatId = update.message().chat().id();
        final String text = update.message().text() != null ? update.message().text() : "";
        final UserSession session = sessionManager.getOrCreate(chatId);

        log.atInfo()
                .addKeyValue("chatId", chatId)
                .addKeyValue("state", session.getState())
                .addKeyValue("text", text)
                .log("Dispatching message");

        // Если пользователь в процессе диалога
        if (session.getState() != UserState.DEFAULT) {
            final boolean isInterruptingCommand = text.startsWith("/") && !DIALOGUE_PASSTHROUGH.contains(text);

            if (isInterruptingCommand) {
                // Любая новая команда прерывает текущий диалог
                log.atInfo()
                        .addKeyValue("chatId", chatId)
                        .addKeyValue("command", text)
                        .log("Command interrupted active dialogue");
                sessionManager.reset(chatId);
                // После сброса обрабатываем как обычную команду
            } else {
                // Продолжаем диалог — делегируем активной команде
                return session.getActiveCommand().handleDialogue(update, session);
            }
        }

        // Стандартная маршрутизация по тексту команды
        final String commandKey = text.split(" ")[0];
        return commandMap.getOrDefault(commandKey, unknownCommand).handle(update);
    }
}
