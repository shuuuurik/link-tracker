package backend.academy.linktracker.scrapper.util;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Утилита для разбора StackOverflow URL и извлечения id вопроса.
 * Поддерживает формат: {@code https://stackoverflow.com/questions/{id}/...}
 */
@UtilityClass
public class StackOverflowUrlParser {

    /** Паттерн для извлечения числового id вопроса из URL */
    private static final Pattern PATTERN = Pattern.compile("https?://stackoverflow\\.com/questions/(\\d+)(?:/.*)?$");

    /**
     * Пытается извлечь id вопроса из URL
     *
     * @param url строка URL
     * @return {@link Optional} с id вопроса или пустой, если URL не подходит
     */
    public static Optional<Long> parse(String url) {
        Matcher m = PATTERN.matcher(url);
        if (!m.matches()) {
            return Optional.empty();
        }
        return Optional.of(Long.parseLong(m.group(1)));
    }
}
