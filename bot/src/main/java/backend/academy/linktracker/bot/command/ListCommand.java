package backend.academy.linktracker.bot.command;

import backend.academy.linktracker.bot.client.ScrapperClient;
import backend.academy.linktracker.bot.dto.LinkResponse;
import backend.academy.linktracker.bot.dto.ListLinksResponse;
import com.pengrad.telegrambot.model.Update;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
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
            ListLinksResponse response = scrapperClient.getLinks(chatId, tagFilter);

            if (response == null || response.links() == null || response.links().isEmpty()) {
                return tagFilter != null ? "Нет ссылок с тегом: " + tagFilter : "Список отслеживаемых ссылок пуст.";
            }

            StringBuilder sb = new StringBuilder("Отслеживаемые ссылки:\n");
            for (LinkResponse link : response.links()) {
                sb.append("- ").append(link.url());
                if (link.tags() != null && !link.tags().isEmpty()) {
                    sb.append(" [").append(String.join(", ", link.tags())).append("]");
                }
                sb.append("\n");
            }
            return sb.toString();

        } catch (Exception e) {
            log.atError()
                    .addKeyValue("chatId", chatId)
                    .addKeyValue("errorType", e.getClass().getSimpleName())
                    .addKeyValue("error", e.getMessage())
                    .log("Failed to get links list");
            return "Не удалось получить список ссылок.";
        }
    }
}
