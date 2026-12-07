package backend.academy.linktracker.scrapper.util;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Утилита для разбора GitHub URL и извлечения параметров репозитория.
 * Поддерживает формат: {@code https://github.com/{owner}/{repo}}
 */
@UtilityClass
public class GitHubUrlParser {

    /** Паттерн для извлечения owner и repo из URL */
    private static final Pattern PATTERN =
            Pattern.compile("https?://github\\.com/([^/]+)/([^/]+?)(?:\\.git)?(?:/.*)?$");

    /**
     * Пытается извлечь параметры репозитория из URL
     *
     * @param url строка URL
     * @return {@link Optional} с результатом или пустой, если URL не подходит
     */
    public static Optional<RepoCoordinates> parse(String url) {
        Matcher m = PATTERN.matcher(url);
        if (!m.matches()) {
            return Optional.empty();
        }
        return Optional.of(new RepoCoordinates(m.group(1), m.group(2)));
    }

    /**
     * Координаты GitHub репозитория
     *
     * @param owner логин владельца
     * @param repo  название репозитория
     */
    public record RepoCoordinates(String owner, String repo) {}
}
