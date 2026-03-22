package backend.academy.linktracker.bot.command;

import backend.academy.linktracker.bot.client.ScrapperClient;
import backend.academy.linktracker.bot.dto.RemoveLinkRequest;
import backend.academy.linktracker.bot.statemachine.UserSession;
import backend.academy.linktracker.bot.statemachine.UserSessionManager;
import backend.academy.linktracker.bot.statemachine.UserState;
import backend.academy.linktracker.bot.util.UrlValidator;
import com.pengrad.telegrambot.model.Update;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

/**
 * Команда {@code /untrack} — запускает диалог удаления ссылки из отслеживания
 * <p>
 * Шаги диалога:
 *  1) запрос URL и удаление через Scrapper.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class UntrackCommand implements DialogueCommand {

    private final UserSessionManager sessionManager;
    private final ScrapperClient scrapperClient;

    @Override
    public String command() {
        return "/untrack";
    }

    @Override
    public String description() {
        return "Прекратить отслеживание ссылки";
    }

    /** Запускает диалог: просит пользователя ввести URL для удаления */
    @Override
    public String handle(Update update) {
        long chatId = update.message().chat().id();
        UserSession session = sessionManager.getOrCreate(chatId);
        session.setState(UserState.WAITING_UNTRACK_URL);
        session.setActiveCommand(this);
        return "Введите ссылку, которую нужно перестать отслеживать:";
    }

    /** Обрабатывает единственный шаг диалога: получение и обработку URL */
    @Override
    public String handleDialogue(Update update, UserSession session) {
        long chatId = update.message().chat().id();
        String url = update.message().text();

        final String normalized = url.trim().toLowerCase();
        if ("/cancel".equals(normalized)) {
            sessionManager.reset(chatId);
            return "Прекращение отслеживания ссылки отменено.";
        }

        if (!UrlValidator.isValid(url)) {
            sessionManager.reset(chatId);
            return "Некорректная ссылка. Поддерживаются только http/https адреса.";
        }

        sessionManager.reset(chatId);

        try {
            RemoveLinkRequest request = RemoveLinkRequest.builder().link(url).build();
            scrapperClient.removeLink(chatId, request);
            log.atInfo().addKeyValue("chatId", chatId).addKeyValue("url", url).log("Link successfully  removed");
            return "Прекращено отслеживание ссылки: " + url;
        } catch (HttpClientErrorException.NotFound e) {
            return "Ссылка не найдена в списке отслеживаемых.";
        } catch (Exception e) {
            log.atError()
                    .addKeyValue("chatId", chatId)
                    .addKeyValue("error", e.getMessage())
                    .log("Failed to remove link");
            return "Не удалось удалить ссылку. Попробуйте позже.";
        }
    }
}
