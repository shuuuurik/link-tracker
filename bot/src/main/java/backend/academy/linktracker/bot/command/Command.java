package backend.academy.linktracker.bot.command;

import com.pengrad.telegrambot.model.Update;

public interface Command {

    /** Строка-ключ команды, например "/start" */
    String command();

    /** Описание команды */
    String description();

    /** Обработка апдейта, возвращает текст ответа */
    String handle(Update update);
}
