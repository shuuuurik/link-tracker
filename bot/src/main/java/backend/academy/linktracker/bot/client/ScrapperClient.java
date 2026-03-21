package backend.academy.linktracker.bot.client;

import backend.academy.linktracker.bot.dto.AddLinkRequest;
import backend.academy.linktracker.bot.dto.LinkResponse;
import backend.academy.linktracker.bot.dto.ListLinksResponse;
import backend.academy.linktracker.bot.dto.RemoveLinkRequest;
import backend.academy.linktracker.bot.properties.ApplicationProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@Slf4j
public class ScrapperClient {

    private final RestClient restClient;

    public ScrapperClient(ApplicationProperties properties) {
        this.restClient = RestClient.builder()
                .baseUrl(properties.getScrapper().getBaseUrl())
                .build();
    }

    public void registerChat(long chatId) {
        log.atInfo().addKeyValue("chatId", chatId).log("Registering chat in scrapper");
        restClient.post().uri("/tg-chat/{id}", chatId).retrieve().toBodilessEntity();
    }

    public LinkResponse addLink(long chatId, AddLinkRequest request) {
        return restClient
                .post()
                .uri("/links")
                .header("Tg-Chat-Id", String.valueOf(chatId))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(LinkResponse.class);
    }

    public LinkResponse removeLink(long chatId, RemoveLinkRequest request) {
        return restClient
                .method(HttpMethod.DELETE)
                .uri("/links")
                .header("Tg-Chat-Id", String.valueOf(chatId))
                .body(request)
                .retrieve()
                .body(LinkResponse.class);
    }

    public ListLinksResponse getLinks(long chatId, String tag) {
        return restClient
                .get()
                .uri(uriBuilder -> {
                    var builder = uriBuilder.path("/links");
                    if (tag != null) {
                        builder = builder.queryParam("tag", tag);
                    }
                    return builder.build();
                })
                .header("Tg-Chat-Id", String.valueOf(chatId))
                .retrieve()
                .body(ListLinksResponse.class);
    }
}
