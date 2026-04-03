package backend.academy.linktracker.scrapper.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record StackOverflowAnswerResponse(List<AnswerItem> items) {

    public record AnswerItem(
            @JsonProperty("answer_id") Long answerId,
            @JsonProperty("body_markdown") String bodyMarkdown,
            @JsonProperty("creation_date") Long creationDate, // Unix timestamp
            @JsonProperty("owner") Owner owner) {

        public record Owner(@JsonProperty("display_name") String displayName) {}
    }
}
