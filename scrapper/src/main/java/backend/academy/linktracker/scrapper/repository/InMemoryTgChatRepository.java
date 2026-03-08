package backend.academy.linktracker.scrapper.repository;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/** In-memory реализация {@link TgChatRepository} */
@Repository
public class InMemoryTgChatRepository implements TgChatRepository {

    private final Set<Long> chats = ConcurrentHashMap.newKeySet();

    @Override
    public void save(long chatId) {
        chats.add(chatId);
    }

    @Override
    public boolean exists(long chatId) {
        return chats.contains(chatId);
    }

    @Override
    public void delete(long chatId) {
        chats.remove(chatId);
    }

    @Override
    public Set<Long> findAll() {
        return Collections.unmodifiableSet(chats);
    }

    public void clear() {
        chats.clear();
    }
}
