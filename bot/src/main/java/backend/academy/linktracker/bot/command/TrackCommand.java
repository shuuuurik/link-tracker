package backend.academy.linktracker.bot.command;

import backend.academy.linktracker.bot.client.ScrapperClient;
import backend.academy.linktracker.bot.dto.AddLinkRequest;
import backend.academy.linktracker.bot.statemachine.UserSession;
import backend.academy.linktracker.bot.statemachine.UserSessionManager;
import backend.academy.linktracker.bot.statemachine.UserState;
import backend.academy.linktracker.bot.util.UrlValidator;
import com.pengrad.telegrambot.model.Update;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

/**
 * Команда {@code /track} - запускает диалог добавления ссылки для отслеживания
 * <p>
 * Шаги диалога:
 *  1) запрос URL
 *  2) запрос тегов и сохранение через Scrapper
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class TrackCommand implements DialogueCommand {

    private final UserSessionManager sessionManager;
    private final ScrapperClient scrapperClient;

    @Override
    public String command() {
        return "/track";
    }

    @Override
    public String description() {
        return "Начать отслеживание ссылки";
    }

    /** Запускает диалог: переводит пользователя в состояние ожидания URL */
    @Override
    public String handle(Update update) {
        // Первый вызов команды — просим URL
        final long chatId = update.message().chat().id();
        final UserSession session = sessionManager.getOrCreate(chatId);
        session.setState(UserState.WAITING_URL);
        session.setActiveCommand(this);
        return "Введите ссылку для отслеживания:";
    }

    /**
     * Обрабатывает очередной шаг диалога в зависимости от текущего состояния сессии.
     */
    @Override
    public String handleDialogue(Update update, UserSession session) {
        final long chatId = update.message().chat().id();
        final String text = update.message().text();

        return switch (session.getState()) {
            case WAITING_URL -> processUrlStep(chatId, text, session);
            case WAITING_TAGS -> processTagsStep(chatId, text, session);
            default -> {
                sessionManager.reset(chatId);
                yield "Что-то пошло не так. Попробуйте /track снова.";
            }
        };
    }

    /** Шаг 1: получаем и валидируем URL от пользователя */
    private String processUrlStep(long chatId, String url, UserSession session) {
        final String normalized = url.trim().toLowerCase();
        if ("/cancel".equals(normalized)) {
            sessionManager.reset(chatId);
            return "Добавление ссылки отменено.";
        }

        if (!UrlValidator.isValid(url)) {
            sessionManager.reset(chatId);
            return "Некорректная ссылка. Поддерживаются только http/https адреса.";
        }

        session.setPendingUrl(url);
        session.setState(UserState.WAITING_TAGS);
        return "Введите теги через запятую (или /skip чтобы пропустить):";
    }

    /** Шаг 2: получаем теги и сохраняем ссылку через Scrapper */
    private String processTagsStep(long chatId, String input, UserSession session) {
        final String normalized = input.trim().toLowerCase();
        if ("/cancel".equals(normalized)) {
            sessionManager.reset(chatId);
            return "Добавление ссылки отменено.";
        }

        List<String> tags = List.of();
        if (!"/skip".equals(normalized)) {
            tags = Arrays.stream(input.split(","))
                    .map(String::trim)
                    .filter(t -> !t.isEmpty())
                    .toList();
        }

        final String url = session.getPendingUrl();
        sessionManager.reset(chatId);

        try {
            final AddLinkRequest request =
                    AddLinkRequest.builder().link(url).tags(tags).build();
            scrapperClient.addLink(chatId, request);
            log.atInfo()
                    .addKeyValue("chatId", chatId)
                    .addKeyValue("url", url)
                    .addKeyValue("tags", tags)
                    .log("Link added");
            return "Ссылка добавлена: " + url;
        } catch (HttpClientErrorException.Conflict e) {
            return "Ссылка уже отслеживается.";
        } catch (Exception e) {
            log.atError()
                    .addKeyValue("chatId", chatId)
                    .addKeyValue("error", e.getMessage())
                    .log("Failed to add link");
            return "Не удалось добавить ссылку. Попробуйте позже.";
        }
    }
}
