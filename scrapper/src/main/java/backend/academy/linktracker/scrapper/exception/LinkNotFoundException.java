package backend.academy.linktracker.scrapper.exception;

/** Выбрасывается при обращении к ссылке, которой нет в отслеживаемых */
public class LinkNotFoundException extends RuntimeException {
    public LinkNotFoundException(String url) {
        super("Link not found: " + url);
    }
}
