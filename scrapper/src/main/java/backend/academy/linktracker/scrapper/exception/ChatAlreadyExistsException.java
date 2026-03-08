package backend.academy.linktracker.scrapper.exception;

/** Выбрасывается при попытке зарегистрировать уже существующий чат */
public class ChatAlreadyExistsException extends RuntimeException {
    public ChatAlreadyExistsException(long chatId) {
        super("Chat already exists: " + chatId);
    }
}
