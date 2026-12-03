package backend.academy.linktracker.bot.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.instancio.Select.field;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import backend.academy.linktracker.bot.client.ScrapperClient;
import com.pengrad.telegrambot.model.Chat;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import org.instancio.Instancio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.HttpClientErrorException;

/** Тесты для {@link StartCommand} */
@ExtendWith(MockitoExtension.class)
public class StartCommandTest {

    @Mock
    ScrapperClient scrapperClient;

    StartCommand startCommand;

    @BeforeEach
    void setUp() {
        startCommand = new StartCommand(scrapperClient);
    }

    private Update buildUpdate(long chatId) {
        return Instancio.of(Update.class)
                .set(field(Message.class, "text"), "/start")
                .set(field(Chat.class, "id"), chatId)
                .create();
    }

    @Test
    void newUser_registersAndReturnsWelcome() {
        // Первый вызов, Scrapper отвечает 200
        doNothing().when(scrapperClient).registerChat(42L);

        String response = startCommand.handle(buildUpdate(42L));

        verify(scrapperClient).registerChat(42L);
        assertThat(response).contains("Добро пожаловать").contains("/help");
    }

    @Test
    void alreadyRegistered_ignores409AndReturnsWelcome() {
        // Scrapper возвращает 409 - чат уже зарегистрирован
        doThrow(HttpClientErrorException.Conflict.class).when(scrapperClient).registerChat(42L);

        String response = startCommand.handle(buildUpdate(42L));

        assertThat(response).contains("Добро пожаловать");
    }

    @Test
    void scrapperUnavailable_stillReturnsWelcome() {
        // Scrapper недоступен (сетевая ошибка)
        doThrow(new RuntimeException("Connection refused")).when(scrapperClient).registerChat(42L);

        String response = startCommand.handle(buildUpdate(42L));
        assertThat(response).isNotBlank();
    }

    @Test
    void usesCorrectChatId() {
        doNothing().when(scrapperClient).registerChat(777L);

        startCommand.handle(buildUpdate(777L));

        verify(scrapperClient).registerChat(777L);
        verify(scrapperClient, never()).registerChat(42L);
    }
}
