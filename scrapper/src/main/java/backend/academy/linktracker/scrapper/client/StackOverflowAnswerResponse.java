package backend.academy.linktracker.scrapper.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Ответ Stack Exchange API со списком ответов на вопрос.
 *
 * @see <a href="https://api.stackexchange.com/docs/answers-on-questions">Stack Exchange Answers API</a>
 */
public record StackOverflowAnswerResponse(List<AnswerItem> items) {

    /**
     * Один ответ на вопрос Stack Exchange.
     *
     * @param answerId     уникальный идентификатор ответа
     * @param bodyMarkdown текст ответа в формате Markdown; используется для превью уведомления
     * @param creationDate дата создания ответа в формате Unix timestamp (секунды)
     * @param owner        автор ответа
     */
    public record AnswerItem(
            @JsonProperty("answer_id") Long answerId,
            @JsonProperty("body_markdown") String bodyMarkdown,
            @JsonProperty("creation_date") Long creationDate, // Unix timestamp
            @JsonProperty("owner") Owner owner) {

        /**
         * Автор ответа на Stack Exchange.
         *
         * @param displayName отображаемое имя пользователя
         */
        public record Owner(@JsonProperty("display_name") String displayName) {}
    }
}
