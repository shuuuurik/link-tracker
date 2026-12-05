package backend.academy.linktracker.bot.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.instancio.Select.field;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.academy.linktracker.bot.client.ScrapperClient;
import backend.academy.linktracker.bot.dto.LinkResponse;
import backend.academy.linktracker.bot.statemachine.UserSession;
import backend.academy.linktracker.bot.statemachine.UserSessionManager;
import backend.academy.linktracker.bot.statemachine.UserState;
import com.pengrad.telegrambot.model.Chat;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import java.net.URI;
import java.util.List;
import org.instancio.Instancio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.HttpClientErrorException;

/** Тесты для {@link TrackCommand} */
@ExtendWith(MockitoExtension.class)
public class TrackCommandTest {
    @Mock
    ScrapperClient scrapperClient;

    UserSessionManager sessionManager = new UserSessionManager();

    TrackCommand trackCommand;

    private static final long CHAT_ID = 42L;

    @BeforeEach
    void setUp() {
        trackCommand = new TrackCommand(sessionManager, scrapperClient);
    }

    private Update buildUpdate(long chatId, String text) {
        return Instancio.of(Update.class)
                .set(field(Message.class, "text"), text)
                .set(field(Chat.class, "id"), chatId)
                .create();
    }

    @Test
    void startsDialogue_returnsUrlPrompt() {
        // первый вызов /track
        String response = trackCommand.handle(buildUpdate(CHAT_ID, "/track"));

        assertThat(response).contains("Введите ссылку");
        // Сессия должна быть в состоянии ожидания URL
        UserSession session = sessionManager.getOrCreate(CHAT_ID);
        assertThat(session.getState()).isEqualTo(UserState.WAITING_URL);
        assertThat(session.getActiveCommand()).isEqualTo(trackCommand);
    }

    @Test
    void validUrl_transitionsToWaitingTags() {
        trackCommand.handle(buildUpdate(CHAT_ID, "/track"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);

        // пользователь вводит корректный URL
        String response = trackCommand.handleDialogue(buildUpdate(CHAT_ID, "https://github.com/user/repo"), session);

        // бот просит теги
        assertThat(response).contains("теги");
        assertThat(session.getState()).isEqualTo(UserState.WAITING_TAGS);
        assertThat(session.getPendingUrl()).isEqualTo("https://github.com/user/repo");
    }

    @Test
    void invalidUrl_resetsSessionAndReturnsError() {
        trackCommand.handle(buildUpdate(CHAT_ID, "/track"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);

        // пользователь вводит невалидный URL
        String response = trackCommand.handleDialogue(buildUpdate(CHAT_ID, "tbank://bad-url"), session);

        // сообщение об ошибке, сессия сброшена
        assertThat(response).contains("Некорректная ссылка");
        assertThat(sessionManager.getOrCreate(CHAT_ID).getState()).isEqualTo(UserState.DEFAULT);
    }

    @Test
    void cancelAtUrlStep_resetSession() {
        trackCommand.handle(buildUpdate(CHAT_ID, "/track"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);

        String response = trackCommand.handleDialogue(buildUpdate(CHAT_ID, "/cancel"), session);

        assertThat(response).contains("отменено");
        assertThat(sessionManager.getOrCreate(CHAT_ID).getState()).isEqualTo(UserState.DEFAULT);
    }

    @Test
    void tagsProvided_savesLinkAndResetsSession() {
        // проводим сессию через оба шага
        trackCommand.handle(buildUpdate(CHAT_ID, "/track"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);
        trackCommand.handleDialogue(buildUpdate(CHAT_ID, "https://github.com/user/repo"), session);

        LinkResponse savedLink = new LinkResponse(1L, URI.create("https://github.com/user/repo"), List.of("work"));
        when(scrapperClient.addLink(eq(CHAT_ID), any())).thenReturn(savedLink);

        // пользователь вводит теги
        String response = trackCommand.handleDialogue(buildUpdate(CHAT_ID, "work, hobby"), session);

        // ссылка добавлена, сессия сброшена
        assertThat(response).contains("Ссылка добавлена");
        assertThat(sessionManager.getOrCreate(CHAT_ID).getState()).isEqualTo(UserState.DEFAULT);
        verify(scrapperClient).addLink(eq(CHAT_ID), any());
    }

    @Test
    void skipTags_savesLinkWithEmptyTags() {
        trackCommand.handle(buildUpdate(CHAT_ID, "/track"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);
        trackCommand.handleDialogue(buildUpdate(CHAT_ID, "https://github.com/user/repo"), session);
        when(scrapperClient.addLink(eq(CHAT_ID), any()))
                .thenReturn(new LinkResponse(1L, URI.create("https://github.com/user/repo"), List.of()));

        // пользователь пропускает теги
        String response = trackCommand.handleDialogue(buildUpdate(CHAT_ID, "/skip"), session);

        assertThat(response).contains("Ссылка добавлена");
        assertThat(sessionManager.getOrCreate(CHAT_ID).getState()).isEqualTo(UserState.DEFAULT);
    }

    @Test
    void linkAlreadyTracked_returnsAlreadyTrackedMessage() {
        // Scrapper отвечает 409 Conflict
        trackCommand.handle(buildUpdate(CHAT_ID, "/track"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);
        trackCommand.handleDialogue(buildUpdate(CHAT_ID, "https://github.com/user/repo"), session);

        when(scrapperClient.addLink(eq(CHAT_ID), any())).thenThrow(HttpClientErrorException.Conflict.class);

        String response = trackCommand.handleDialogue(buildUpdate(CHAT_ID, "/skip"), session);

        assertThat(response).contains("уже отслеживается");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/CANCEL", "/Cancel", "/cAnCeL"})
    void cancelCaseInsensitive_atUrlStep_resetsSession(String cancelInput) {
        trackCommand.handle(buildUpdate(CHAT_ID, "/track"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);

        String response = trackCommand.handleDialogue(buildUpdate(CHAT_ID, cancelInput), session);

        assertThat(response).contains("отменено");
        assertThat(sessionManager.getOrCreate(CHAT_ID).getState()).isEqualTo(UserState.DEFAULT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/SKIP", "/Skip", "/sKiP"})
    void skipCaseInsensitive_savesLinkWithEmptyTags(String skipInput) {
        trackCommand.handle(buildUpdate(CHAT_ID, "/track"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);
        trackCommand.handleDialogue(buildUpdate(CHAT_ID, "https://github.com/user/repo"), session);
        when(scrapperClient.addLink(eq(CHAT_ID), any()))
                .thenReturn(new LinkResponse(1L, URI.create("https://github.com/user/repo"), List.of()));

        String response = trackCommand.handleDialogue(buildUpdate(CHAT_ID, skipInput), session);

        assertThat(response).contains("Ссылка добавлена");
    }

    @Test
    void url_preservesOriginalCase() {
        trackCommand.handle(buildUpdate(CHAT_ID, "/track"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);

        // URL с заглавными буквами в пути
        trackCommand.handleDialogue(buildUpdate(CHAT_ID, "https://github.com/User/Repo"), session);

        // Сохранился оригинальный URL, не lowercased
        assertThat(session.getPendingUrl()).isEqualTo("https://github.com/User/Repo");
    }
}
