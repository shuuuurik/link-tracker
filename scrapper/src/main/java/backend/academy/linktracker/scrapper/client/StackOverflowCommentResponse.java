package backend.academy.linktracker.scrapper.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Ответ Stack Exchange API со списком комментариев к вопросу.
 *
 * @see <a href="https://api.stackexchange.com/docs/comments-on-questions">Stack Exchange Comments API</a>
 */
public record StackOverflowCommentResponse(List<CommentItem> items) {

    /**
     * Один комментарий к вопросу на Stack Exchange.
     *
     * @param commentId    уникальный идентификатор комментария
     * @param bodyMarkdown текст комментария в формате Markdown (используется для превью)
     * @param creationDate дата создания в формате Unix timestamp (секунды)
     * @param owner        автор комментария
     */
    public record CommentItem(
            @JsonProperty("comment_id") Long commentId,
            @JsonProperty("body_markdown") String bodyMarkdown,
            @JsonProperty("creation_date") Long creationDate, // Unix timestamp
            @JsonProperty("owner") Owner owner) {

        /**
         * Автор комментария на Stack Exchange.
         *
         * @param displayName отображаемое имя пользователя
         */
        public record Owner(@JsonProperty("display_name") String displayName) {}
    }
}
