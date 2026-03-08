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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.HttpClientErrorException;

/** Тесты для {@link UntrackCommand} */
@ExtendWith(MockitoExtension.class)
public class UntrackCommandTest {
    @Mock
    ScrapperClient scrapperClient;

    UserSessionManager sessionManager = new UserSessionManager();
    UntrackCommand untrackCommand;

    private static final long CHAT_ID = 42L;

    @BeforeEach
    void setUp() {
        untrackCommand = new UntrackCommand(sessionManager, scrapperClient);
    }

    private Update buildUpdate(long chatId, String text) {
        return Instancio.of(Update.class)
                .set(field(Message.class, "text"), text)
                .set(field(Chat.class, "id"), chatId)
                .create();
    }

    @Test
    void startsDialogue_returnsUrlPrompt() {
        String response = untrackCommand.handle(buildUpdate(CHAT_ID, "/untrack"));

        assertThat(response).contains("Введите ссылку");
        assertThat(sessionManager.getOrCreate(CHAT_ID).getState()).isEqualTo(UserState.WAITING_UNTRACK_URL);
    }

    @Test
    void validUrl_removesLinkAndResetsSession() {
        untrackCommand.handle(buildUpdate(CHAT_ID, "/untrack"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);
        when(scrapperClient.removeLink(eq(CHAT_ID), any()))
                .thenReturn(new LinkResponse(1L, URI.create("https://github.com/user/repo"), List.of()));

        String response = untrackCommand.handleDialogue(buildUpdate(CHAT_ID, "https://github.com/user/repo"), session);

        assertThat(response).contains("Прекращено отслеживание");
        assertThat(sessionManager.getOrCreate(CHAT_ID).getState()).isEqualTo(UserState.DEFAULT);
        verify(scrapperClient).removeLink(eq(CHAT_ID), any());
    }

    @Test
    void invalidUrl_resetsAndReturnsError() {
        untrackCommand.handle(buildUpdate(CHAT_ID, "/untrack"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);

        String response = untrackCommand.handleDialogue(buildUpdate(CHAT_ID, "not-a-url"), session);

        assertThat(response).contains("Некорректная ссылка");
        assertThat(sessionManager.getOrCreate(CHAT_ID).getState()).isEqualTo(UserState.DEFAULT);
    }

    @Test
    void linkNotFound_returnsNotFoundMessage() {
        untrackCommand.handle(buildUpdate(CHAT_ID, "/untrack"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);
        when(scrapperClient.removeLink(eq(CHAT_ID), any())).thenThrow(HttpClientErrorException.NotFound.class);

        String response = untrackCommand.handleDialogue(buildUpdate(CHAT_ID, "https://github.com/user/repo"), session);

        assertThat(response).contains("не найдена");
    }

    @Test
    void cancel_resetsSession() {
        untrackCommand.handle(buildUpdate(CHAT_ID, "/untrack"));
        UserSession session = sessionManager.getOrCreate(CHAT_ID);

        String response = untrackCommand.handleDialogue(buildUpdate(CHAT_ID, "/cancel"), session);

        assertThat(response).contains("отменено");
        assertThat(sessionManager.getOrCreate(CHAT_ID).getState()).isEqualTo(UserState.DEFAULT);
    }
}
