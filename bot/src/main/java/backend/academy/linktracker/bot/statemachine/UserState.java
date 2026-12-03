package backend.academy.linktracker.bot.statemachine;

public enum UserState {

    /** Нет активного диалога, состояние по умолчанию */
    DEFAULT,

    /** Ожидание ввода URL после команды {@code /track} */
    WAITING_URL,

    /**
     * Ожидание ввода тегов после успешной валидации URL в {@code /track}.
     * Прекращается вызовом команды {@code /cancel}
     */
    WAITING_TAGS,

    /** Ожидание ввода URL после команды {@code /untrack} */
    WAITING_UNTRACK_URL
}
