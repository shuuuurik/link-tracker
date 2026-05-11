package backend.academy.linktracker.bot.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.instancio.Select.field;
import static org.mockito.Mockito.when;

import backend.academy.linktracker.bot.client.ScrapperClient;
import backend.academy.linktracker.bot.dto.LinkResponse;
import backend.academy.linktracker.bot.dto.ListLinksResponse;
import com.pengrad.telegrambot.model.Chat;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import java.net.URI;
import java.util.List;
import org.instancio.Instancio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Тесты для {@link ListCommand} */
@ExtendWith(MockitoExtension.class)
public class ListCommandTest {
    @Mock
    ScrapperClient scrapperClient;

    @InjectMocks
    ListCommand listCommand;

    private Update buildUpdate(long chatId, String text) {
        return Instancio.of(Update.class)
                .set(field(Message.class, "text"), text)
                .set(field(Chat.class, "id"), chatId)
                .create();
    }

    @Test
    void noLinks_returnsEmptyMessage() {
        when(scrapperClient.getLinks(1L, null)).thenReturn(new ListLinksResponse(List.of(), 0));

        String response = listCommand.handle(buildUpdate(1L, "/list"));

        assertThat(response).contains("пуст");
    }

    @Test
    void withLinks_returnsFormattedList() {
        List<LinkResponse> links =
                List.of(new LinkResponse(1L, URI.create("https://github.com/user/repo"), List.of("work")));
        when(scrapperClient.getLinks(1L, null)).thenReturn(new ListLinksResponse(links, 1));

        String response = listCommand.handle(buildUpdate(1L, "/list"));

        assertThat(response).contains("github.com/user/repo").contains("work");
    }

    @Test
    void withTagFilter_returnsFilteredList() {
        List<LinkResponse> links = List.of(
                new LinkResponse(1L, URI.create("https://github.com/a/a"), List.of("work")),
                new LinkResponse(2L, URI.create("https://github.com/b/b"), List.of("hobby")));
        when(scrapperClient.getLinks(1L, "work")).thenReturn(new ListLinksResponse(List.of(links.getFirst()), 1));

        String response = listCommand.handle(buildUpdate(1L, "/list work"));

        // первая ссылка есть, второй нет
        assertThat(response).contains("github.com/a/a").doesNotContain("github.com/b/b");
    }

    @Test
    void tagFilterNoMatches_returnsNoLinksMessage() {
        List<LinkResponse> links =
                List.of(new LinkResponse(1L, URI.create("https://github.com/a/a"), List.of("hobby")));
        when(scrapperClient.getLinks(1L, "work")).thenReturn(new ListLinksResponse(List.of(), 0));

        String response = listCommand.handle(buildUpdate(1L, "/list work"));

        assertThat(response.toLowerCase()).contains("нет ссылок");
    }
}
