package backend.academy.linktracker.bot;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.academy.linktracker.bot.dto.LinkUpdate;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.client.WireMock;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.wiremock.spring.EnableWireMock;

/** Интеграционные тесты для {@code POST /updates} в Bot сервисе */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestJacksonConfig.class})
@ActiveProfiles("test")
@EnableWireMock
public class BotApiIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void postUpdates_validBody_returns200() throws Exception {
        stubFor(WireMock.post(urlMatching("/bot[^/]+/sendMessage"))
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

        // Корректное тело по OpenAPI контракту
        LinkUpdate update = LinkUpdate.builder()
                .id(1L)
                .url("https://github.com/user/repo")
                .description("Обнаружено обновление")
                .tgChatIds(List.of(123L))
                .build();

        mockMvc.perform(MockMvcRequestBuilders.post("/updates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk());
    }

    @Test
    void postUpdates_invalidUrl_returns400() throws Exception {
        // URL не является валидным URI
        String invalidBody = """
                {
                  "id": 1,
                  "url": "not-a-uri",
                  "description": "test",
                  "tgChatIds": [123]
                }
                """;

        mockMvc.perform(MockMvcRequestBuilders.post("/updates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest());
    }
}
