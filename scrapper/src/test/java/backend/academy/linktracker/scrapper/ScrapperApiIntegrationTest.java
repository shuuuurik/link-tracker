package backend.academy.linktracker.scrapper;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.academy.linktracker.scrapper.dto.AddLinkRequest;
import backend.academy.linktracker.scrapper.dto.RemoveLinkRequest;
import backend.academy.linktracker.scrapper.repository.inmemory.InMemorySubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.inmemory.InMemoryTgChatRepository;
import backend.academy.linktracker.scrapper.repository.inmemory.InMemoryTrackedUrlRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Интеграционные тесты HTTP-слоя в Scrapper сервисе */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestJacksonConfig.class})
@ActiveProfiles("test")
public class ScrapperApiIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    InMemoryTgChatRepository chatRepository;

    @Autowired
    InMemorySubscriptionRepository subscriptionRepository;

    @Autowired
    InMemoryTrackedUrlRepository trackedUrlRepository;

    @BeforeEach
    void setUp() {
        chatRepository.clear();
        subscriptionRepository.clear();
        trackedUrlRepository.clear();
    }

    // Тест 3.1: Добавление и получение ссылки
    @Test
    void testAddAndGetLink() throws Exception {
        // Шаг 1: регистрация чата
        mockMvc.perform(MockMvcRequestBuilders.post("/tg-chat/1")).andExpect(status().isOk());

        // Шаг 2: добавление ссылки
        AddLinkRequest request = AddLinkRequest.builder()
                .link("https://github.com/user/repo")
                .tags(List.of("work"))
                .build();
        mockMvc.perform(MockMvcRequestBuilders.post("/links")
                        .header("Tg-Chat-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://github.com/user/repo"));

        // Шаг 3: получение списка ссылок
        mockMvc.perform(MockMvcRequestBuilders.get("/links").header("Tg-Chat-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.links", hasSize(1)))
                .andExpect(jsonPath("$.links[0].url").value("https://github.com/user/repo"));
    }

    // Тест 3.2: Добавление и удаление ссылки
    @Test
    void testAddAndDeleteLink() throws Exception {
        // Шаг 1: регистрация чата
        mockMvc.perform(MockMvcRequestBuilders.post("/tg-chat/1")).andExpect(status().isOk());

        // Шаг 2: добавление ссылки
        AddLinkRequest request = AddLinkRequest.builder()
                .link("https://github.com/user/repo")
                .tags(List.of("work"))
                .build();
        mockMvc.perform(MockMvcRequestBuilders.post("/links")
                        .header("Tg-Chat-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://github.com/user/repo"));

        //  Шаг 3: удаление ссылки
        RemoveLinkRequest removeLinkRequest = new RemoveLinkRequest("https://github.com/user/repo");
        mockMvc.perform(MockMvcRequestBuilders.delete("/links")
                        .header("Tg-Chat-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(removeLinkRequest)))
                .andExpect(status().isOk());

        // Шаг 4: проверка списка ссылок (должен быть пуст)
        mockMvc.perform(MockMvcRequestBuilders.get("/links").header("Tg-Chat-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.links", hasSize(0)));
    }

    // Тест 3.3: Удаление ссылки из несуществующего чата
    @Test
    void testDeleteFromNonExistentChat_returns4xx() throws Exception {
        // Регистрируем чат 1 и добавляем ссылку
        mockMvc.perform(MockMvcRequestBuilders.post("/tg-chat/1")).andExpect(status().isOk());
        mockMvc.perform(MockMvcRequestBuilders.post("/links")
                        .header("Tg-Chat-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"link\": \"https://github.com/user/repo\", \"tags\": []}"))
                .andExpect(status().isOk());

        // Пытаемся удалить от имени несуществующего чата 999
        mockMvc.perform(MockMvcRequestBuilders.delete("/links")
                        .header("Tg-Chat-Id", "999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"link\": \"https://github.com/user/repo\"}"))
                .andExpect(status().isNotFound()); // ChatNotFoundException - 404

        // Убеждаемся что ссылка не удалилась из чата 1
        mockMvc.perform(MockMvcRequestBuilders.get("/links").header("Tg-Chat-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.links", hasSize(1)));
    }

    // Тест 3.4: Добавление ссылки в несуществующий чат
    @Test
    void testAddLinkToNonExistentChat_returnsNotFound() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.post("/tg-chat/1")).andExpect(status().isOk());

        // chatId: 2 не зарегистрирован
        mockMvc.perform(MockMvcRequestBuilders.post("/links")
                        .header("Tg-Chat-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"link\": \"https://github.com/user/repo\", \"tags\": []}"))
                .andExpect(status().isNotFound());
    }

    // Тест 3.5: Работа с удалённым чатом
    @Test
    void testAddLinkToDeletedChat_returnsError() throws Exception {
        // Регистрируем и удаляем чат
        mockMvc.perform(MockMvcRequestBuilders.post("/tg-chat/1")).andExpect(status().isOk());
        mockMvc.perform(MockMvcRequestBuilders.delete("/tg-chat/1")).andExpect(status().isOk());

        // Пытаемся добавить ссылку в удалённый чат
        mockMvc.perform(MockMvcRequestBuilders.post("/links")
                        .header("Tg-Chat-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"link\": \"https://github.com/user/repo\", \"tags\": []}"))
                .andExpect(status().isNotFound());
    }

    // Тест 3.6: Удаление несуществующего чата
    @Test
    void testDeleteNonExistentChat_returns404() throws Exception {
        // Чат не зарегистрирован — удаление должно вернуть 404
        mockMvc.perform(MockMvcRequestBuilders.delete("/tg-chat/1")).andExpect(status().isNotFound());
    }

    @Test
    void registerChat_duplicate_returns409() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.post("/tg-chat/1")).andExpect(status().isOk());
        // Повторная регистрация — ChatAlreadyExistsException → 409
        mockMvc.perform(MockMvcRequestBuilders.post("/tg-chat/1")).andExpect(status().isConflict());
    }

    @Test
    void addLink_duplicate_returns409() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.post("/tg-chat/1")).andExpect(status().isOk());
        String body = "{\"link\": \"https://github.com/user/repo\", \"tags\": []}";

        mockMvc.perform(MockMvcRequestBuilders.post("/links")
                        .header("Tg-Chat-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        // Повторное добавление той же ссылки - 409
        mockMvc.perform(MockMvcRequestBuilders.post("/links")
                        .header("Tg-Chat-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }
}
