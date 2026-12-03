package backend.academy.linktracker.bot.util;

import java.net.URI;

/** Утилита для проверки корректности URL */
public final class UrlValidator {
    private UrlValidator() {}

    /**
     * Проверяет, является ли строка валидным http/https URL
     *
     * @param url строка для проверки
     * @return {@code true} если URL корректен
     */
    public static boolean isValid(String url) {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            return "http".equals(scheme) || "https".equals(scheme);
        } catch (Exception e) {
            return false;
        }
    }
}
