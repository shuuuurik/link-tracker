package backend.academy.linktracker.scrapper.service;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.scrapper.client.GitHubIssueResponse;
import backend.academy.linktracker.scrapper.client.StackOverflowAnswerResponse;
import backend.academy.linktracker.scrapper.client.StackOverflowCommentResponse;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Тесты для {@link UpdateMessageFormatter} */
public class UpdateMessageFormatterTest {

    private final UpdateMessageFormatter formatter = new UpdateMessageFormatter();

    // ----- GitHub -----

    @Test
    void formatGitHubIssue_issue_containsRequiredFields() {
        var user = new GitHubIssueResponse.GitHubUserResponse("alice");
        var issue = new GitHubIssueResponse(
                42L,
                "Fix NPE in parser",
                "Some description",
                OffsetDateTime.parse("2026-04-04T10:00:00Z"),
                OffsetDateTime.parse("2026-04-04T10:00:00Z"),
                user,
                null); // null pullRequest => Issue

        String result = formatter.formatGitHubIssue(issue);

        assertThat(result).contains("Issue");
        assertThat(result).contains("Fix NPE in parser");
        assertThat(result).contains("alice");
        assertThat(result).contains("Some description");
    }

    @Test
    void formatGitHubIssue_pullRequest_containsPullRequestLabel() {
        // pullRequest != null => isPullRequest() == true
        var issue = new GitHubIssueResponse(
                1L,
                "Add feature X",
                "PR body",
                OffsetDateTime.now(),
                OffsetDateTime.now(),
                new GitHubIssueResponse.GitHubUserResponse("bob"),
                new Object());

        String result = formatter.formatGitHubIssue(issue);

        assertThat(result).contains("Pull Request");
        assertThat(result).doesNotContain("Issue");
    }

    @Test
    void formatGitHubIssue_nullUser_fallsBackToUnknown() {
        var issue =
                new GitHubIssueResponse(1L, "Title", "Body", OffsetDateTime.now(), OffsetDateTime.now(), null, null);

        assertThat(formatter.formatGitHubIssue(issue)).contains("unknown");
    }

    // ----- StackOverflow answers -----

    @Test
    void formatStackOverflowAnswer_containsRequiredFields() {
        var owner = new StackOverflowAnswerResponse.AnswerItem.Owner("Charlie");
        var answer = new StackOverflowAnswerResponse.AnswerItem(100L, "This is the answer body", 1705312800L, owner);

        String result = formatter.formatStackOverflowAnswer("How to parse JSON?", answer);

        assertThat(result).contains("How to parse JSON?");
        assertThat(result).contains("Charlie");
        assertThat(result).contains("This is the answer body");
    }

    @Test
    void formatStackOverflowAnswer_nullOwner_fallsBackToUnknown() {
        var answer = new StackOverflowAnswerResponse.AnswerItem(1L, "Body", 0L, null);

        assertThat(formatter.formatStackOverflowAnswer("Question", answer)).contains("unknown");
    }

    // ----- StackOverflow comments -----

    @Test
    void formatStackOverflowComment_containsRequiredFields() {
        var owner = new StackOverflowCommentResponse.CommentItem.Owner("Dave");
        var comment = new StackOverflowCommentResponse.CommentItem(200L, "Interesting comment", 1705312800L, owner);

        String result = formatter.formatStackOverflowComment("Some question", comment);

        assertThat(result).contains("Some question");
        assertThat(result).contains("Dave");
        assertThat(result).contains("Interesting comment");
    }

    // ----- truncate -----

    @Test
    void truncate_shortText_returnsAsIs() {
        assertThat(formatter.truncate("Hello")).isEqualTo("Hello");
    }

    @Test
    void truncate_exactlyPreviewLength_returnsAsIs() {
        String text = "a".repeat(200);
        assertThat(formatter.truncate(text)).isEqualTo(text);
    }

    @Test
    void truncate_longText_isTruncatedWithEllipsis() {
        String text = "a".repeat(300);

        String result = formatter.truncate(text);

        // Длина должна быть 200 символов + "..."
        assertThat(result).hasSize(203);
        assertThat(result).endsWith("...");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void truncate_nullOrBlank_returnsPlaceholder(String input) {
        assertThat(formatter.truncate(input)).isEqualTo("(нет описания)");
    }
}
