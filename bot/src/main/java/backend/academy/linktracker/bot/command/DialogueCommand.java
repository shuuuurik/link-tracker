package backend.academy.linktracker.bot.command;

import backend.academy.linktracker.bot.statemachine.UserSession;
import com.pengrad.telegrambot.model.Update;

/**
 * Расширение {@link Command} для команд, требующих многошагового диалога.
 * Реализации должны хранить логику каждого шага в {@link #handleDialogue}.
 */
public interface DialogueCommand extends Command {

    /**
     * Обрабатывает сообщение пользователя в контексте активного диалога.
     *
     * @param update  входящее сообщение
     * @param session текущая сессия пользователя с промежуточными данными
     * @return текст ответа
     */
    String handleDialogue(Update update, UserSession session);
}
