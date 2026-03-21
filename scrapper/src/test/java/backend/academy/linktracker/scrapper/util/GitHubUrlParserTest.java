package backend.academy.linktracker.scrapper.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Тесты для {@link GitHubUrlParser} */
public class GitHubUrlParserTest {

    @Test
    void standardUrl_extractsOwnerAndRepo() {
        Optional<GitHubUrlParser.RepoCoordinates> result =
                GitHubUrlParser.parse("https://github.com/spring-projects/spring-boot");

        assertThat(result).isPresent();
        assertThat(result.get().owner()).isEqualTo("spring-projects");
        assertThat(result.get().repo()).isEqualTo("spring-boot");
    }

    @Test
    void urlWithTrailingSlash_extractsCorrectly() {
        Optional<GitHubUrlParser.RepoCoordinates> result = GitHubUrlParser.parse("https://github.com/user/repo/");

        assertThat(result).isPresent();
    }

    @Test
    void urlWithSubPath_extractsRepoWithoutPath() {
        // URL вида /user/repo/issues/123 - repo всё равно должен быть "repo"
        Optional<GitHubUrlParser.RepoCoordinates> result =
                GitHubUrlParser.parse("https://github.com/user/repo/issues/123");

        assertThat(result).isPresent();
        assertThat(result.get().repo()).isEqualTo("repo");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://stackoverflow.com/questions/12345",
                "https://example.com",
                "not-a-url",
                "https://github.com/only-owner" // нет repo
            })
    void nonGithubOrInvalidUrl_returnsEmpty(String url) {
        assertThat(GitHubUrlParser.parse(url)).isEmpty();
    }
}
