package backend.academy.linktracker.scrapper.client;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.properties.ApplicationProperties;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class BotClient {

    private final RestClient restClient;

    public BotClient(ApplicationProperties appProperties) {
        this.restClient = RestClient.builder()
                .baseUrl(appProperties.getBot().getBaseUrl())
                .build();
    }

    public void sendUpdate(LinkUpdate update) {
        restClient
                .post()
                .uri("/updates")
                .contentType(MediaType.APPLICATION_JSON)
                .body(update)
                .retrieve()
                .toBodilessEntity();
    }
}
