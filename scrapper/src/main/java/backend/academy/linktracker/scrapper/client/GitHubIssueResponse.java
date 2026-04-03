package backend.academy.linktracker.scrapper.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;

public record GitHubIssueResponse(
        @JsonProperty("number") Long number,
        @JsonProperty("title") String title,
        @JsonProperty("body") String body,
        @JsonProperty("created_at") OffsetDateTime createdAt,
        @JsonProperty("updated_at") OffsetDateTime updatedAt,
        @JsonProperty("user") GitHubUserResponse user,
        @JsonProperty("pull_request") Object pullRequest) {

    public boolean isPullRequest() {
        return pullRequest != null;
    }

    public record GitHubUserResponse(@JsonProperty("login") String login) {}
}
