package backend.academy.linktracker.scrapper.repository.inmemory;

import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory реализация {@link TrackedUrlRepository} */
public class InMemoryTrackedUrlRepository implements TrackedUrlRepository {

    private final Map<String, TrackedUrl> storage = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong(1);

    @Override
    public List<String> findAllUrls() {
        return new ArrayList<>(storage.keySet());
    }

    @Override
    public List<String> findAllUrlsPaged(int limit, int offset) {
        throw new UnsupportedOperationException("Not supported");
    }

    @Override
    public long countAllUrls() {
        throw new UnsupportedOperationException("Not supported");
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
