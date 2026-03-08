package backend.academy.linktracker.scrapper.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Декларативный HTTP-клиент для GitHub REST API */
@HttpExchange
public interface GitHubClient {

    /**
     * Получает информацию о репозитории
     *
     * @param owner владелец репозитория (логин)
     * @param repo  название репозитория
     * @return данные репозитория {@link GitHubRepoResponse}, включая дату последнего обновления
     */
    @GetExchange("/repos/{owner}/{repo}")
    GitHubRepoResponse getRepository(@PathVariable String owner, @PathVariable String repo);
}
