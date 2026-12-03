package backend.academy.linktracker.bot.statemachine;

import backend.academy.linktracker.bot.command.DialogueCommand;
import lombok.Getter;
import lombok.Setter;

/** Контейнер для промежуточных данных диалога */
@Getter
@Setter
public class UserSession {
    private UserState state = UserState.DEFAULT;

    /** URL, который пользователь вводит в процессе команды {@code /track} или {@code /untrack} */
    private String pendingUrl;

    // Команда, которая соответствует текущему диалогу
    private DialogueCommand activeCommand;
}
