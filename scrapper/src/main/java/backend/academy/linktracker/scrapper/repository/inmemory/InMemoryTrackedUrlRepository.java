package backend.academy.linktracker.scrapper.repository.inmemory;

import backend.academy.linktracker.scrapper.entity.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Repository;

/** In-memory реализация {@link TrackedUrlRepository} */
@Repository
public class InMemoryTrackedUrlRepository implements TrackedUrlRepository {

    private final Map<String, TrackedUrl> storage = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong(1);

    @Override
    public List<String> findAllUrls() {
        return new ArrayList<>(storage.keySet());
    }

    @Override
    public Optional<TrackedUrl> findByUrl(String url) {
        return Optional.ofNullable(storage.get(url));
    }

    @Override
    public TrackedUrl getOrCreate(String url) {
        return storage.computeIfAbsent(url, u -> new TrackedUrl(idSequence.getAndIncrement(), u, null));
    }

    @Override
    public void updateLastUpdated(String url, OffsetDateTime lastUpdatedAt) {
        storage.computeIfPresent(url, (u, existing) -> new TrackedUrl(existing.id(), u, lastUpdatedAt));
    }

    /** Очищает все данные. Используется только в тестах */
    public void clear() {
        storage.clear();
    }
}
