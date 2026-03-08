package backend.academy.linktracker.bot.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Тесты для {@link UrlValidator} */
public class UrlValidatorTest {
    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://github.com/user/repo",
                "http://stackoverflow.com/questions/12345",
                "https://example.com",
                "http://example.com/path?query=1"
            })
    void isValid_validUrls_returnsTrue(String url) {
        assertThat(UrlValidator.isValid(url)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "tbank://github.com/user/repo", // неизвестная схема
                "ftp://example.com", // ftp не поддерживается
                "not-a-url", // не URL
                "", // пустая строка
                "github.com/user/repo" // без схемы
            })
    void isValid_invalidUrls_returnsFalse(String url) {
        assertThat(UrlValidator.isValid(url)).isFalse();
    }
}
