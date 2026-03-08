package backend.academy.linktracker.scrapper.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.util.List;

public record StackOverflowResponse(List<QuestionResponse> items) {
    public record QuestionResponse(
            @JsonProperty("question_id") Long id,
            @JsonProperty("title") String title,
            @JsonProperty("last_activity_date") OffsetDateTime lastActivityDate) {}
}
