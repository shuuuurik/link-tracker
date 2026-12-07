package backend.academy.linktracker.scrapper.client;

import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Декларативный HTTP-клиент для GitHub REST API */
@HttpExchange
public interface GitHubClient {

    /**
     * Получает информацию о репозитории.
     *
     * @param owner владелец репозитория (логин)
     * @param repo  название репозитория
     * @return данные репозитория {@link GitHubRepoResponse}, включая дату последнего обновления
     */
    @GetExchange("/repos/{owner}/{repo}")
    GitHubRepoResponse getRepository(@PathVariable String owner, @PathVariable String repo);

    /**
     * Возвращает список Issues и Pull Requests, созданных или обновлённых после указанной даты.
     * <a href="https://docs.github.com/en/rest/issues/issues?apiVersion=2022-11-28">docs.github.com</a>
     *
     * @param owner владелец репозитория (логин)
     * @param repo название репозитория
     * @param since дата и время в формате ISO 8601, после которых были созданы/обновлены issues
     * @param state фильтр по состоянию: {@code open}, {@code closed} или {@code all}
     * @param sort поле для сортировки результатов: {@code created}, {@code updated} или {@code comments}
     * @param direction порядок сортировки: {@code asc} (по возрастанию) или {@code desc} (по убыванию)
     * @return список объектов {@link GitHubIssueResponse} с данными об issues и pull requests
     */
    @GetExchange("/repos/{owner}/{repo}/issues")
    List<GitHubIssueResponse> getIssues(
            @PathVariable String owner,
            @PathVariable String repo,
            @RequestParam String since,
            @RequestParam String state,
            @RequestParam String sort,
            @RequestParam String direction);
}
