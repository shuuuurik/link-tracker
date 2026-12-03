package backend.academy.linktracker.bot.command;

import backend.academy.linktracker.bot.client.ScrapperClient;
import backend.academy.linktracker.bot.dto.LinkResponse;
import backend.academy.linktracker.bot.dto.ListLinksResponse;
import com.pengrad.telegrambot.model.Update;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ListCommand implements Command {

    private final ScrapperClient scrapperClient;

    @Override
    public String command() {
        return "/list";
    }

    @Override
    public String description() {
        return "Список отслеживаемых ссылок";
    }

    @Override
    public String handle(Update update) {
        long chatId = update.message().chat().id();
        String[] parts = update.message().text().split(" ", 2);
        String tagFilter = parts.length > 1 ? parts[1].trim() : null;

        try {
            ListLinksResponse response = scrapperClient.getLinks(chatId);
            if (response == null || response.links() == null || response.links().isEmpty()) {
                return "Список отслеживаемых ссылок пуст.";
            }

            List<LinkResponse> links = response.links();
            if (tagFilter != null) {
                final String tag = tagFilter;
                links = links.stream()
                        .filter(l -> l.tags() != null && l.tags().contains(tag))
                        .toList();
            }

            if (links.isEmpty()) {
                return "Нет ссылок с тегом: " + tagFilter;
            }

            StringBuilder sb = new StringBuilder("Отслеживаемые ссылки:\n");
            for (LinkResponse link : links) {
                sb.append("- ").append(link.url());
                if (link.tags() != null && !link.tags().isEmpty()) {
                    sb.append(" [").append(String.join(", ", link.tags())).append("]");
                }
                sb.append("\n");
            }
            return sb.toString();

        } catch (Exception e) {
            return "Не удалось получить список ссылок.";
        }
    }
}
