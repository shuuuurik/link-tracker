package backend.academy.linktracker.bot;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;

import backend.academy.linktracker.bot.telegram.TelegramUpdateHandler;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.utility.BotUtils;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.wiremock.spring.EnableWireMock;

@SpringBootTest
@ActiveProfiles("test")
@EnableWireMock
public class BotCommandsIntegrationTest {

    @Autowired
    TelegramUpdateHandler telegramUpdateHandler;

    @BeforeEach
    void stubTelegramApi() {
        stubFor(post(urlMatching("/bot[^/]+/sendMessage"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody("""
                    {
                      "ok": true,
                      "result": {
                        "message_id": 1,
                        "chat": { "id": 12345, "type": "private" },
                        "date": 1234567890,
                        "text": "ok"
                      }
                    }
                    """)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/START", "/Start", "/sTaRt"})
    void startCommand_caseInsensitive_sendsWelcomeMessage() {
        final Update update = buildUpdate("/start");
        telegramUpdateHandler.process(update);

        verify(postRequestedFor(urlMatching("/bot[^/]+/sendMessage"))
                .withRequestBody(containing(encode("Добро пожаловать"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/HELP", "/Help"})
    void helpCommand_caseInsensitive_sendsCommandList() {
        final Update update = buildUpdate("/help");
        telegramUpdateHandler.process(update);

        verify(postRequestedFor(urlMatching("/bot[^/]+/sendMessage"))
                .withRequestBody(containing(encode("/start")))
                .withRequestBody(containing(encode("/help"))));
    }

    @Test
    void unknownCommand_sendsErrorMessage() {
        final Update update = buildUpdate("/unknown");
        telegramUpdateHandler.process(update);

        verify(postRequestedFor(urlMatching("/bot[^/]+/sendMessage"))
                .withRequestBody(containing(encode("Неизвестная команда"))));
    }

    private Update buildUpdate(String text) {
        String json = """
            {
              "update_id": 1,
              "message": {
                "message_id": 1,
                "from": { "id": 987654321, "is_bot": false, "first_name": "Alex" },
                "chat": { "id": 12345, "type": "private" },
                "date": 1234567890,
                "text": "%s"
              }
            }
            """.formatted(text);
        return BotUtils.parseUpdate(json);
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
