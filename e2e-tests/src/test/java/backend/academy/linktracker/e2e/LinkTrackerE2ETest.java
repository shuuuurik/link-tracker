package backend.academy.linktracker.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.wiremock.integrations.testcontainers.WireMockContainer;

/**
 * End-to-end тест: Bot и Scrapper запущены в Docker контейнерах,
 * общаются по HTTP. GitHub/StackOverflow API замокированы через WireMock-контейнер.
 *
 * <p>Перед запуском теста необходимо собрать .jar и образы:
 * <pre>
 *   mvn package -DskipTests
 *   docker build -t link-tracker/bot:test ./bot
 *   docker build -t link-tracker/scrapper:test ./scrapper
 * </pre>
 */
@Testcontainers
@EnabledIfSystemProperty(named = "e2e.enabled", matches = "true")
public class LinkTrackerE2ETest {

    static final Network NETWORK = Network.newNetwork();

    static final WireMockContainer WIREMOCK = new WireMockContainer("wiremock/wiremock:3.3.1")
            .withNetwork(NETWORK)
            .withNetworkAliases("wiremock");

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withNetwork(NETWORK)
            .withNetworkAliases("postgres")
            .withDatabaseName("scrapper")
            .withUsername("user")
            .withPassword("pass");

    /**
     * Bot-контейнер.
     * Telegram API заменяем на WireMock - Bot будет слать sendMessage туда
     */
    @SuppressWarnings("resource")
    static final GenericContainer<?> BOT = new GenericContainer<>("link-tracker/bot:latest")
            .withNetwork(NETWORK)
            .withNetworkAliases("bot")
            .withExposedPorts(8080)
            .withEnv("APP_TELEGRAM_TOKEN", "test-token:fake")
            .withEnv("APP_TELEGRAM_URL", "http://wiremock:8080/bot")
            .withEnv("APP_SCRAPPER_BASE_URL", "http://scrapper:8081")
            .waitingFor(Wait.forHttp("/actuator/health").forPort(8080).withStartupTimeout(Duration.ofSeconds(90)));

    /**
     * Scrapper-контейнер.
     * GitHub и StackOverflow API заменяем на WireMock.
     * Уведомления отправляет в Bot-контейнер.
     */
    @SuppressWarnings("resource")
    static final GenericContainer<?> SCRAPPER = new GenericContainer<>("link-tracker/scrapper:latest")
            .withNetwork(NETWORK)
            .withNetworkAliases("scrapper")
            .withExposedPorts(8081)
            .withEnv("SPRING_DATASOURCE_URL", "jdbc:postgresql://postgres:5432/scrapper")
            .withEnv("SPRING_DATASOURCE_USERNAME", "user")
            .withEnv("SPRING_DATASOURCE_PASSWORD", "pass")
            .withEnv("APP_ACCESS_TYPE", "SQL")
            .withEnv("APP_GITHUB_URL", "http://wiremock:8080")
            .withEnv("APP_GITHUB_TOKEN", "fake-github-token")
            .withEnv("APP_STACKOVERFLOW_URL", "http://wiremock:8080")
            .withEnv("APP_STACKOVERFLOW_KEY", "fake-so-key")
            .withEnv("APP_STACKOVERFLOW_ACCESS_KEY", "fake-so-access")
            .withEnv("APP_BOT_BASE_URL", "http://bot:8080")
            // Интервал планировщика - для тестов 1 секунда
            .withEnv("APP_SCHEDULER_INTERVAL", "1s")
            .dependsOn(POSTGRES)
            .waitingFor(Wait.forHttp("/actuator/health").forPort(8081).withStartupTimeout(Duration.ofSeconds(90)));

    /** HTTP-клиент для запросов к Bot-контейнеру из теста */
    static RestClient botClient;

    /** HTTP-клиент для запросов к Scrapper-контейнеру из теста */
    static RestClient scrapperClient;

    /**
     * HTTP-клиент для WireMock Admin API.
     * Через него настраиваем stub-ы и проверяем историю запросов
     */
    static RestClient wireMockAdminClient;

    @BeforeAll
    static void startContainers() {
        WIREMOCK.start();

        // WireMock Admin API — для настройки заглушек программно
        wireMockAdminClient = RestClient.builder()
                .baseUrl("http://" + WIREMOCK.getHost() + ":" + WIREMOCK.getMappedPort(8080))
                .build();

        stubTelegramFallback();
        stubTelegramSendMessage();

        POSTGRES.start();

        BOT.start();
        SCRAPPER.start();

        botClient = RestClient.builder()
                .baseUrl("http://" + BOT.getHost() + ":" + BOT.getMappedPort(8080))
                .build();

        scrapperClient = RestClient.builder()
                .baseUrl("http://" + SCRAPPER.getHost() + ":" + SCRAPPER.getMappedPort(8081))
                .build();
    }

    /** Сбрасываем все WireMock stub-ы перед каждым тестом */
    @BeforeEach
    void resetWireMock() {
        wireMockAdminClient.delete().uri("/__admin/mappings").retrieve().toBodilessEntity();

        wireMockAdminClient.delete().uri("/__admin/requests").retrieve().toBodilessEntity();

        stubTelegramFallback();
        stubTelegramSendMessage();
    }

    @AfterAll
    static void stopContainers() {
        SCRAPPER.stop();
        BOT.stop();
        WIREMOCK.stop();
        NETWORK.close();
    }

    /**
     * Smoke-тест: Scrapper регистрирует чат и добавляет ссылку.
     * Проверяет что оба сервиса стартовали и API доступно.
     */
    @Test
    void smoke_scrapperAndBotAreAlive() {
        var scrapperHealth =
                scrapperClient.get().uri("/actuator/health").retrieve().body(String.class);

        var botHealth = botClient.get().uri("/actuator/health").retrieve().body(String.class);

        assertThat(scrapperHealth).contains("UP");
        assertThat(botHealth).contains("UP");
    }

    /**
     * E2E сценарий: два чата подписываются на разные ссылки с тегами.
     *
     * <p>Цепочка:
     * 1. Регистрируем чат 1 и чат 2 в Scrapper
     * 2. Чат 1 добавляет GitHub-ссылку с тегом "work"
     * 3. Чат 1 добавляет StackOverflow-ссылку с тегом "java"
     * 4. Чат 2 добавляет ту же GitHub-ссылку с тегом "personal"
     * 5. Чат 1 запрашивает список — видит обе своих ссылки с правильными тегами
     * 6. Чат 2 запрашивает список — видит только свою ссылку
     * 7. Чат 1 удаляет GitHub-ссылку — остаётся только StackOverflow
     * 8. Повторный GET у чата 1 — одна ссылка
     */
    @Test
    void subscriptions_multipleChatsWithTags_isolatedAndCorrect() {
        // Регистрируем два чата
        registerChat(301);
        registerChat(302);

        // Чат 1: две ссылки с разными тегами
        addLink(301, "https://github.com/user/repo", "work");
        addLink(301, "https://stackoverflow.com/questions/12345", "java");

        // Чат 2: та же GitHub-ссылка, но с другим тегом
        addLink(302, "https://github.com/user/repo", "personal");

        // Чат 1 видит обе своих ссылки
        String chat1Links = getLinks(301);
        assertThat(chat1Links).contains("github.com/user/repo");
        assertThat(chat1Links).contains("stackoverflow.com/questions/12345");
        assertThat(chat1Links).contains("work");
        assertThat(chat1Links).contains("java");
        // Чат 1 НЕ видит тег чата 2
        assertThat(chat1Links).doesNotContain("personal");

        // Чат 2 видит только свою ссылку
        String chat2Links = getLinks(302);
        assertThat(chat2Links).contains("github.com/user/repo");
        assertThat(chat2Links).contains("personal");
        assertThat(chat2Links).doesNotContain("stackoverflow");

        // Чат 1 удаляет GitHub-ссылку
        removeLink(301, "https://github.com/user/repo");

        // У чата 1 осталась только StackOverflow-ссылка
        String chat1LinksAfter = getLinks(301);
        assertThat(chat1LinksAfter).doesNotContain("github.com");
        assertThat(chat1LinksAfter).contains("stackoverflow.com");

        // У чата 2 GitHub-ссылка осталась — удаление изолировано по чату
        String chat2LinksAfter = getLinks(302);
        assertThat(chat2LinksAfter).contains("github.com/user/repo");
    }

    /**
     * E2E сценарий: удаление чата удаляет все его подписки,
     * но не затрагивает подписки других чатов на те же ссылки.
     *
     * <p>Цепочка:
     * 1. Регистрируем чат 401 и чат 402
     * 2. Оба добавляют одну и ту же ссылку
     * 3. Удаляем чат 401
     * 4. Чат 401 больше не существует — повторная регистрация возвращает 200 (не 409)
     * 5. Чат 402 по-прежнему видит свою ссылку
     */
    @Test
    void deleteChat_cascadesSubscriptions_otherChatsUnaffected() {
        registerChat(401);
        registerChat(402);

        addLink(401, "https://github.com/user/repo", "shared");
        addLink(402, "https://github.com/user/repo", "shared");

        // Удаляем чат 401
        var deleteResp = scrapperClient.delete().uri("/tg-chat/401").retrieve().toBodilessEntity();
        assertThat(deleteResp.getStatusCode().value()).isEqualTo(200);

        // Чат 401 удалён — можно зарегистрировать снова без 409
        var reRegisterResp = scrapperClient
                .post()
                .uri("/tg-chat/401")
                .retrieve()
                .onStatus(HttpStatusCode::isError, (_, _) -> {})
                .toBodilessEntity();
        assertThat(reRegisterResp.getStatusCode().value()).isEqualTo(200);

        // У чата 402 ссылка осталась
        String chat402Links = getLinks(402);
        assertThat(chat402Links).contains("github.com/user/repo");
    }

    /**
     * E2E сценарий: полная цепочка уведомления об обновлении.
     * Планировщик Scrapper обнаруживает обновление GitHub и уведомляет Bot
     *
     * <p>Цепочка:
     * GitHub API (WireMock) -> Scrapper scheduler -> POST /updates -> Bot -> sendMessage (WireMock)
     *
     * <p>WireMock Scenario имитирует "появление" обновления:
     * первый тик Scrapper получает старую дату (baseline),
     * второй тик получает новую дату → обновление обнаружено → уведомление.
     */
    @Test
    void scheduler_detectsUpdate_notifiesBot() {
        stubGitHubApiWithScenario(
                OffsetDateTime.now().minusHours(2).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                OffsetDateTime.now().plusHours(1).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));

        registerChat(501);
        addLink(501, "https://github.com/user/repo", "work");

        // Ждём максимум 10 секунд пока планировщик (интервал 1s) сработает
        // ~1s: первый тик -> GitHub вернул pastDate -> knownDate = pastDate, нет уведомления
        // ~2s: второй тик -> GitHub вернул futureDate -> futureDate > pastDate -> sendMessage
        Awaitility.await()
                .atMost(10, TimeUnit.SECONDS)
                .pollInterval(500, TimeUnit.MILLISECONDS)
                .untilAsserted(() -> {
                    // WireMock Admin API: /__admin/requests — история входящих запросов
                    String requests = wireMockAdminClient
                            .get()
                            .uri("/__admin/requests")
                            .retrieve()
                            .body(String.class);

                    // Scrapper обратился к GitHub Issues API
                    assertThat(requests).contains("/repos/user/repo/issues");
                    // Bot отправил сообщение в Telegram
                    assertThat(requests).contains("/sendMessage");
                });
    }

    /** Дублирующая регистрация чата возвращает 409 */
    @Test
    void scrapper_duplicateChat_returns409() {
        registerChat(601);

        var resp = scrapperClient
                .post()
                .uri("/tg-chat/601")
                .retrieve()
                .onStatus(HttpStatusCode::isError, (_, _) -> {})
                .toBodilessEntity();

        assertThat(resp.getStatusCode().value()).isEqualTo(409);
    }

    /** Дублирующая подписка на ссылку возвращает 409 */
    @Test
    void addLink_duplicate_returns409() {
        registerChat(602);
        addLink(602, "https://github.com/user/repo", "work");

        var resp = scrapperClient
                .post()
                .uri("/links")
                .header("Tg-Chat-Id", "602")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"link\": \"https://github.com/user/repo\", \"tags\": [\"work\"]}")
                .retrieve()
                .onStatus(HttpStatusCode::isError, (_, _) -> {})
                .toBodilessEntity();

        assertThat(resp.getStatusCode().value()).isEqualTo(409);
    }

    /** Удаление несуществующей ссылки возвращает 404 */
    @Test
    void removeLink_notFound_returns404() {
        registerChat(603);

        var resp = scrapperClient
                .method(HttpMethod.DELETE)
                .uri("/links")
                .header("Tg-Chat-Id", "603")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"link\": \"https://github.com/nonexistent/repo\"}")
                .retrieve()
                .onStatus(HttpStatusCode::isError, (_, _) -> {})
                .toBodilessEntity();

        assertThat(resp.getStatusCode().value()).isEqualTo(404);
    }

    /** Bot возвращает 200 на валидный POST /updates и реально вызывает sendMessage */
    @Test
    void bot_receiveValidUpdate_callsSendMessage() {
        String validUpdate = """
                {
                  "id": 1,
                  "url": "https://github.com/user/repo",
                  "description": "Update detected",
                  "tgChatIds": [42]
                }
                """;

        var response = botClient
                .post()
                .uri("/updates")
                .contentType(MediaType.APPLICATION_JSON)
                .body(validUpdate)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (_, _) -> {})
                .toBodilessEntity();

        assertThat(response.getStatusCode().value()).isEqualTo(200);

        // Дополнительно проверяем что Bot действительно обратился к Telegram
        Awaitility.await().atMost(3, TimeUnit.SECONDS).untilAsserted(() -> {
            String requests = wireMockAdminClient
                    .get()
                    .uri("/__admin/requests")
                    .retrieve()
                    .body(String.class);
            assertThat(requests).contains("/sendMessage");
        });
    }

    /** Bot возвращает 400 на невалидный POST /updates (пустое тело) */
    @Test
    void bot_receiveInvalidUpdate_returns400() {
        var response = botClient
                .post()
                .uri("/updates")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{}")
                .retrieve()
                .onStatus(HttpStatusCode::isError, (_, _) -> {})
                .toBodilessEntity();

        assertThat(response.getStatusCode().value()).isEqualTo(400);
    }

    // ---------------------------
    // Вспомогательные методы HTTP
    // ---------------------------

    /** Регистрирует чат в Scrapper и проверяет 200 */
    private void registerChat(long chatId) {
        var resp = scrapperClient.post().uri("/tg-chat/" + chatId).retrieve().toBodilessEntity();
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
    }

    /** Добавляет ссылку с одним тегом для чата */
    private void addLink(long chatId, String url, String tag) {
        var resp = scrapperClient
                .post()
                .uri("/links")
                .header("Tg-Chat-Id", String.valueOf(chatId))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"link\": \"" + url + "\", \"tags\": [\"" + tag + "\"]}")
                .retrieve()
                .toBodilessEntity();
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
    }

    /** Удаляет подписку чата на ссылку */
    private void removeLink(long chatId, String url) {
        scrapperClient
                .method(HttpMethod.DELETE)
                .uri("/links")
                .header("Tg-Chat-Id", String.valueOf(chatId))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"link\": \"" + url + "\"}")
                .retrieve()
                .toBodilessEntity();
    }

    /** Возвращает тело ответа GET /links для чата как строку для проверок */
    private String getLinks(long chatId) {
        return scrapperClient
                .get()
                .uri("/links")
                .header("Tg-Chat-Id", String.valueOf(chatId))
                .retrieve()
                .body(String.class);
    }

    // --------------------
    // WireMock stub-методы
    // --------------------

    /**
     * Базовый fallback stub для всех запросов к Telegram Bot API.
     * Приоритет 5 (низкий) — срабатывает только если нет более специфичного stub-а.
     * Ответ result:[] валиден для методов не возвращающих объект (setMyCommands и др.).
     */
    private static void stubTelegramFallback() {
        String stub = """
                {
                  "priority": 5,
                  "request": {
                    "method": "ANY",
                    "urlPattern": "/bot.*"
                  },
                  "response": {
                    "status": 200,
                    "headers": { "Content-Type": "application/json" },
                    "body": "{\\"ok\\": true, \\"result\\": []}"
                  }
                }
                """;

        wireMockAdminClient
                .post()
                .uri("/__admin/mappings")
                .contentType(MediaType.APPLICATION_JSON)
                .body(stub)
                .retrieve()
                .toBodilessEntity();
    }

    /** Специфичный stub для sendMessage с приоритетом выше fallback-а */
    private static void stubTelegramSendMessage() {
        String stub = """
            {
              "priority": 1,
              "request": {
                "method": "POST",
                "urlPattern": "/bot.*/sendMessage"
              },
              "response": {
                "status": 200,
                "headers": { "Content-Type": "application/json" },
                "body": "{\\"ok\\": true, \\"result\\": {\\"message_id\\": 1, \\"date\\": 0, \\"chat\\": {\\"id\\": 42, \\"type\\": \\"private\\"}}}"
              }
            }
            """;

        wireMockAdminClient
                .post()
                .uri("/__admin/mappings")
                .contentType(MediaType.APPLICATION_JSON)
                .body(stub)
                .retrieve()
                .toBodilessEntity();
    }

    /**
     * Двухэтапный сценарий GitHub API для теста обнаружения обновления.
     * <p>Этап 1: инициализация - GET /repos/{owner}/{repo} возвращает метаданные репозитория
     * с датой в прошлом (pastDate). Scrapper сохраняет эту дату как baseline, уведомления нет
     *
     * <p>Этап 2: обнаружение обновления — GET /repos/{owner}/{repo}/issues возвращает
     * новый Issue, созданный после baseline-даты (futureDate). Scrapper отправляет уведомление в Bot.
     */
    private void stubGitHubApiWithScenario(String pastDate, String futureDate) {
        // Шаг 1: первый запрос к метаданным репозитория (инициализация baseline) -> отдаём старую дату, переключаем
        // сценарий
        // Scrapper вызывает GET /repos/{owner}/{repo} чтобы узнать updated_at
        String repoMetaStub = """
            {
              "scenarioName": "github-update",
              "requiredScenarioState": "Started",
              "newScenarioState": "Initialized",
              "request": {
                "method": "GET",
                "urlPattern": "/repos/[^/]+/[^/]+$"
              },
              "response": {
                "status": 200,
                "headers": { "Content-Type": "application/json" },
                "body": "{\\"updated_at\\": \\"%s\\", \\"pushed_at\\": \\"%s\\"}"
              }
            }
            """.formatted(pastDate, pastDate);

        // Шаг 2: запрос списка Issues после инициализации (все последующие запросы)
        // Scrapper вызывает GET /repos/{owner}/{repo}/issues?since=...
        // Возвращаем новый Issue с новой датой - это триггер для уведомления
        String issuesStub = """
            {
              "scenarioName": "github-update",
              "requiredScenarioState": "Initialized",
              "request": {
                "method": "GET",
                "urlPattern": "/repos/[^/]+/[^/]+/issues.*"
              },
              "response": {
                "status": 200,
                "headers": { "Content-Type": "application/json" },
                "body": "[{\\"number\\": 1, \\"title\\": \\"New feature\\", \\"body\\": \\"Description\\", \\"created_at\\": \\"%s\\", \\"updated_at\\": \\"%s\\", \\"user\\": {\\"login\\": \\"alice\\"}, \\"pull_request\\": null}]"
              }
            }
            """.formatted(futureDate, futureDate);

        wireMockAdminClient
                .post()
                .uri("/__admin/mappings")
                .contentType(MediaType.APPLICATION_JSON)
                .body(repoMetaStub)
                .retrieve()
                .toBodilessEntity();

        wireMockAdminClient
                .post()
                .uri("/__admin/mappings")
                .contentType(MediaType.APPLICATION_JSON)
                .body(issuesStub)
                .retrieve()
                .toBodilessEntity();
    }
}
