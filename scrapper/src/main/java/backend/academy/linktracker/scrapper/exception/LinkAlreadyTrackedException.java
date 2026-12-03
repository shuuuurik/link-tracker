package backend.academy.linktracker.scrapper.exception;

/** Выбрасывается при попытке добавить уже отслеживаемую ссылку */
public class LinkAlreadyTrackedException extends RuntimeException {
    public LinkAlreadyTrackedException(String url) {
        super("Link already tracked: " + url);
    }
}
