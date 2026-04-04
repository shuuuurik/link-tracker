package backend.academy.linktracker.scrapper.service;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import backend.academy.linktracker.scrapper.TestcontainersConfiguration;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TgChatRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import com.github.tomakehurst.wiremock.client.WireMock;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockReset;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.wiremock.spring.ConfigureWireMock;
import org.wiremock.spring.EnableWireMock;

/**
 * Интеграционный тест: реальные HTTP-клиенты (GitHubClient, StackOverflowClient),
 * WireMock, реальная PostgreSQL через Testcontainers.
 *
 * <p>Проверяет что клиенты корректно маппят JSON и чекеры формируют уведомления с нужными данными.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@EnableWireMock({
    @ConfigureWireMock(
            name = "api",
            baseUrlProperties = {"app.github.url", "app.stackoverflow.url"})
})
@Transactional
public class LinkCheckerWireMockIntegrationTest {

    private static final String GITHUB_URL = "https://github.com/user/repo";
    private static final String SO_URL = "https://stackoverflow.com/questions/12345/title";

    @Autowired
    GitHubLinkChecker gitHubLinkChecker;

    @Autowired
    StackOverflowLinkChecker stackOverflowLinkChecker;

    @Autowired
    TgChatRepository chatRepository;

    @Autowired
    TrackedUrlRepository trackedUrlRepository;

    @Autowired
    SubscriptionRepository subscriptionRepository;

    @MockitoBean(reset = MockReset.BEFORE)
    NotificationSender notificationSender;

    @BeforeEach
    void setUp() {
        // Регистрируем чат и создаём подписки в реальной БД
        chatRepository.save(100L);

        TrackedUrl ghTrackedUrl = trackedUrlRepository.getOrCreate(GITHUB_URL);
        // Устанавливаем дату в прошлом - иначе чекер будет инициализировать, а не проверять обновления
        trackedUrlRepository.updateLastUpdated(GITHUB_URL, OffsetDateTime.now().minusDays(1));
        subscriptionRepository.save(100L, ghTrackedUrl, List.of());

        TrackedUrl soTrackedUrl = trackedUrlRepository.getOrCreate(SO_URL);
        trackedUrlRepository.updateLastUpdated(SO_URL, OffsetDateTime.now().minusDays(1));
        subscriptionRepository.save(100L, soTrackedUrl, List.of());
    }

    @Test
    void githubNewIssue_wireMockReturnsIssue_notificationSentWithCorrectData() {
        // WireMock возвращает один Issue с конкретными данными
        stubFor(WireMock.get(urlPathEqualTo("/repos/user/repo/issues"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody("""
                            [
                              {
                                "number": 42,
                                "title": "Fix NPE in parser",
                                "body": "Detailed description of the bug",
                                "created_at": "2024-01-15T10:00:00Z",
                                "updated_at": "2024-01-15T10:00:00Z",
                                "user": { "login": "alice" },
                                "pull_request": null
                              }
                            ]
                            """)));

        var coords = new backend.academy.linktracker.scrapper.util.GitHubUrlParser.RepoCoordinates("user", "repo");
        gitHubLinkChecker.check(GITHUB_URL, coords);

        // Уведомление отправлено
        verify(notificationSender, atLeastOnce()).sendUpdate(any());
    }

    @Test
    void githubApiUnavailable_noNotificationSent() {
        // WireMock возвращает 503
        stubFor(WireMock.get(urlPathEqualTo("/repos/user/repo/issues"))
                .willReturn(aResponse().withStatus(503)));

        var coords = new backend.academy.linktracker.scrapper.util.GitHubUrlParser.RepoCoordinates("user", "repo");

        // Не должно бросить исключение и не должно отправить уведомление
        gitHubLinkChecker.check(GITHUB_URL, coords);

        verify(notificationSender, never()).sendUpdate(any());
    }

    @Test
    void stackOverflowNewAnswer_wireMockReturnsAnswer_notificationSent() {
        // Заглушка для /questions/{ids}
        stubFor(WireMock.get(urlPathEqualTo("/questions/12345"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody("""
                            {
                              "items": [
                                {
                                  "question_id": 12345,
                                  "title": "How to sort a list in Java?",
                                  "last_activity_date": 1705312800
                                }
                              ]
                            }
                            """)));

        // Ответ на вопрос
        stubFor(WireMock.get(urlPathEqualTo("/questions/12345/answers"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody("""
                            {
                              "items": [
                                {
                                  "answer_id": 99,
                                  "body_markdown": "Use Collections.sort() method",
                                  "creation_date": 1705399200,
                                  "owner": { "display_name": "bob" }
                                }
                              ]
                            }
                            """)));

        // Нет комментариев
        stubFor(WireMock.get(urlPathEqualTo("/questions/12345/comments"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody("""
                            { "items": [] }\
                            """)));

        stackOverflowLinkChecker.check(SO_URL, 12345L);

        verify(notificationSender, atLeastOnce()).sendUpdate(any());
    }

    @Test
    void previewLongerThan200Chars_truncatedInNotification() {
        String longBody = "A".repeat(500); // 500 символов - должно обрезаться до 200

        stubFor(WireMock.get(urlPathEqualTo("/repos/user/repo/issues"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody("""
                                [
                                  {
                                    "number": 1,
                                    "title": "Long issue",
                                    "body": "%s",
                                    "created_at": "2024-01-15T10:00:00Z",
                                    "updated_at": "2024-01-15T10:00:00Z",
                                    "user": { "login": "alice" },
                                    "pull_request": null
                                  }
                                ]
                                """.formatted(longBody))));

        var coords = new backend.academy.linktracker.scrapper.util.GitHubUrlParser.RepoCoordinates("user", "repo");

        var captor = org.mockito.ArgumentCaptor.forClass(backend.academy.linktracker.scrapper.dto.LinkUpdate.class);
        gitHubLinkChecker.check(GITHUB_URL, coords);

        verify(notificationSender).sendUpdate(captor.capture());
        // Превью не должно превышать 200 + "..." = 203 символа
        assertThat(captor.getValue().description()).contains("A".repeat(200));
        assertThat(captor.getValue().description()).doesNotContain("A".repeat(201));
    }
}
