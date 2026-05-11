package backend.academy.linktracker.scrapper.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;

/**
 * Ответ GitHub REST API с данными об Issue или Pull Request.
 *
 * <p>GitHub возвращает Issues и Pull Requests через один эндпоинт {@code /repos/{owner}/{repo}/issues}.
 * Отличить PR от Issue можно по наличию поля {@code pull_request}: если оно присутствует — это PR.
 *
 * @param number      номер Issue или PR в репозитории
 * @param title       заголовок Issue или PR
 * @param body        описание в формате Markdown; может быть {@code null} если описание не заполнено
 * @param createdAt   дата и время создания
 * @param updatedAt   дата и время последнего обновления
 * @param user        автор Issue или PR
 * @param pullRequest служебный объект, присутствующий только у Pull Requests; {@code null} для Issues
 *
 * @see <a href="https://docs.github.com/en/rest/issues/issues?apiVersion=2022-11-28">GitHub Issues API</a>
 */
public record GitHubIssueResponse(
        @JsonProperty("number") Long number,
        @JsonProperty("title") String title,
        @JsonProperty("body") String body,
        @JsonProperty("created_at") OffsetDateTime createdAt,
        @JsonProperty("updated_at") OffsetDateTime updatedAt,
        @JsonProperty("user") GitHubUserResponse user,
        @JsonProperty("pull_request") Object pullRequest) {

    /**
     * Определяет, является ли данный объект Pull Request.
     * GitHub включает поле {@code pull_request} только для PR, для Issues оно отсутствует.
     *
     * @return {@code true} если это Pull Request, {@code false} если это Issue
     */
    public boolean isPullRequest() {
        return pullRequest != null;
    }

    /**
     * Автор Issue или Pull Request на GitHub.
     *
     * @param login уникальный логин пользователя на GitHub
     */
    public record GitHubUserResponse(@JsonProperty("login") String login) {}
}
