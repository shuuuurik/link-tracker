package backend.academy.linktracker.bot.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.instancio.Select.field;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import backend.academy.linktracker.bot.statemachine.UserSession;
import backend.academy.linktracker.bot.statemachine.UserSessionManager;
import backend.academy.linktracker.bot.statemachine.UserState;
import com.pengrad.telegrambot.model.Chat;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import java.util.Map;
import org.instancio.Instancio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Тесты для {@link CommandDispatcher} */
@ExtendWith(MockitoExtension.class)
public class CommandDispatcherTest {

    @Mock
    Command startCommand;

    @Mock
    DialogueCommand trackCommand;

    @Mock
    UnknownCommand unknownCommand;

    UserSessionManager sessionManager = new UserSessionManager();
    CommandDispatcher dispatcher;

    private static final long CHAT_ID = 1L;

    @BeforeEach
    void setUp() {
        //        when(startCommand.command()).thenReturn("/start");

        dispatcher = new CommandDispatcher(Map.of("/start", startCommand), unknownCommand, sessionManager);
    }

    private Update buildUpdate(long chatId, String text) {
        return Instancio.of(Update.class)
                .set(field(Message.class, "text"), text)
                .set(field(Chat.class, "id"), chatId)
                .create();
    }

    @Test
    void knownCommand_callsCorrectHandler() {
        when(startCommand.handle(any())).thenReturn("Welcome!");

        String result = dispatcher.dispatch(buildUpdate(CHAT_ID, "/start"));

        assertThat(result).isEqualTo("Welcome!");
        verify(startCommand).handle(any());
    }

    @Test
    void unknownCommand_callsUnknownHandler() {
        when(unknownCommand.handle(any())).thenReturn("Unknown command");

        String result = dispatcher.dispatch(buildUpdate(CHAT_ID, "/nonexistent"));

        verify(unknownCommand).handle(any());
        assertThat(result).isEqualTo("Unknown command");
    }

    @Test
    void duringDialogue_delegatesToActiveCommand() {
        UserSession session = sessionManager.getOrCreate(CHAT_ID);
        session.setState(UserState.WAITING_URL);
        session.setActiveCommand(trackCommand);

        when(trackCommand.handleDialogue(any(), eq(session))).thenReturn("Enter tags");

        // Пользователь вводит URL (не команду)
        String result = dispatcher.dispatch(buildUpdate(CHAT_ID, "https://github.com/x/y"));

        // Передал управление активной команде
        verify(trackCommand).handleDialogue(any(), eq(session));
        verifyNoInteractions(startCommand, unknownCommand);
        assertThat(result).isEqualTo("Enter tags");
    }

    @Test
    void newCommandDuringDialogue_interruptsDialogue() {
        UserSession session = sessionManager.getOrCreate(CHAT_ID);
        session.setState(UserState.WAITING_URL);
        session.setActiveCommand(trackCommand);

        when(startCommand.handle(any())).thenReturn("Welcome!");

        // Пользователь вводит другую команду
        String result = dispatcher.dispatch(buildUpdate(CHAT_ID, "/start"));

        // Диалог прерван, сессия сброшена, обработана новая команда
        verifyNoInteractions(trackCommand);
        verify(startCommand).handle(any());
        assertThat(sessionManager.getOrCreate(CHAT_ID).getState()).isEqualTo(UserState.DEFAULT);
        assertThat(result).isEqualTo("Welcome!");
    }

    @Test
    void cancelDuringDialogue_passedToActiveCommand() {
        UserSession session = sessionManager.getOrCreate(CHAT_ID);
        session.setState(UserState.WAITING_URL);
        session.setActiveCommand(trackCommand);
        when(trackCommand.handleDialogue(any(), any())).thenReturn("Cancelled");

        String result = dispatcher.dispatch(buildUpdate(CHAT_ID, "/cancel"));

        verify(trackCommand).handleDialogue(any(), any());
        verifyNoInteractions(startCommand);
        assertThat(result).isEqualTo("Cancelled");
    }
}
