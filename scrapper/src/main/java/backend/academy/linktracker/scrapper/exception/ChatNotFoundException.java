package backend.academy.linktracker.scrapper.exception;

/** Выбрасывается при обращении к незарегистрированному чату */
public class ChatNotFoundException extends RuntimeException {
    public ChatNotFoundException(long chatId) {
        super("Chat not found: " + chatId);
    }
}
