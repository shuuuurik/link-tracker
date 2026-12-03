package backend.academy.linktracker.scrapper.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Тесты для {@link StackOverflowUrlParser} */
public class StackOverflowUrlParserTest {

    @Test
    void standardUrl_extractsQuestionId() {
        Optional<Long> result = StackOverflowUrlParser.parse(
                "https://stackoverflow.com/questions/11227809/why-is-processing-a-sorted-array-faster-than-processing-an-unsorted-array");

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(11227809L);
    }

    @Test
    void urlWithoutTitle_extractsId() {
        Optional<Long> result = StackOverflowUrlParser.parse("https://stackoverflow.com/questions/12345");

        assertThat(result).hasValue(12345L);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"https://github.com/user/repo", "https://stackoverflow.com/users/12345", "https://example.com"})
    void nonStackOverflowUrl_returnsEmpty(String url) {
        assertThat(StackOverflowUrlParser.parse(url)).isEmpty();
    }
}
