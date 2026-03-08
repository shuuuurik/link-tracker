package backend.academy.linktracker.bot.statemachine;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Потокобезопасное хранилище сессий в памяти */
@Component
public class UserSessionManager {

    private final Map<Long, UserSession> sessions = new ConcurrentHashMap<>();

    public UserSession getOrCreate(long chatId) {
        return sessions.computeIfAbsent(chatId, _ -> new UserSession());
    }

    public void reset(long chatId) {
        sessions.put(chatId, new UserSession());
    }
}
