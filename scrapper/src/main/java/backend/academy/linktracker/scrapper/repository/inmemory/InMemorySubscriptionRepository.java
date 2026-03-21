package backend.academy.linktracker.scrapper.repository.inmemory;

import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory реализация {@link SubscriptionRepository} */
public class InMemorySubscriptionRepository implements SubscriptionRepository {

    /** Основной индекс: chatId -> список подписок этого чата */
    private final Map<Long, List<Subscription>> byChatId = new ConcurrentHashMap<>();

    /** Вторичный индекс: url -> список подписок на этот URL */
    private final Map<String, List<Subscription>> byUrl = new ConcurrentHashMap<>();

    private final AtomicLong idSequence = new AtomicLong(1);

    @Override
    public Subscription save(long chatId, TrackedUrl trackedUrl, List<String> tags) {
        Subscription sub = new Subscription(idSequence.getAndIncrement(), chatId, trackedUrl, List.copyOf(tags));
        byChatId.computeIfAbsent(chatId, k -> new CopyOnWriteArrayList<>()).add(sub);
        byUrl.computeIfAbsent(trackedUrl.url(), k -> new CopyOnWriteArrayList<>())
                .add(sub);
        return sub;
    }

    @Override
    public Optional<Subscription> findByChatIdAndUrl(long chatId, String url) {
        List<Subscription> chatSubs = byChatId.get(chatId);
        if (chatSubs == null) {
            return Optional.empty();
        }
        return chatSubs.stream().filter(s -> s.trackedUrl().url().equals(url)).findFirst();
    }

    @Override
    public List<Subscription> findAllByChatId(long chatId) {
        List<Subscription> subs = byChatId.get(chatId);
        return subs != null ? List.copyOf(subs) : Collections.emptyList();
    }

    @Override
    public List<Subscription> findAllByChatIdAndTag(long chatId, String tag) {
        throw new UnsupportedOperationException("Not supported");
    }

    @Override
    public List<Subscription> findAllByUrl(String url) {
        List<Subscription> subs = byUrl.get(url);
        return subs != null ? List.copyOf(subs) : Collections.emptyList();
    }

    @Override
    public Optional<Subscription> deleteByChatIdAndUrl(long chatId, String url) {
        List<Subscription> chatSubs = byChatId.get(chatId);
        if (chatSubs == null) {
            return Optional.empty();
        }

        Optional<Subscription> found =
                chatSubs.stream().filter(s -> s.trackedUrl().url().equals(url)).findFirst();

        found.ifPresent(sub -> {
            chatSubs.remove(sub);

            List<Subscription> urlSubs = byUrl.get(url);
            if (urlSubs != null) {
                urlSubs.remove(sub);
                if (urlSubs.isEmpty()) {
                    byUrl.remove(url);
                }
            }
        });

        return found;
    }

    @Override
    public void deleteAllByChatId(long chatId) {
        List<Subscription> removed = byChatId.remove(chatId);
        if (removed == null) {
            return;
        }
        removed.forEach(sub -> {
            List<Subscription> urlSubs = byUrl.get(sub.trackedUrl().url());
            if (urlSubs != null) {
                urlSubs.remove(sub);
                if (urlSubs.isEmpty()) {
                    byUrl.remove(sub.trackedUrl().url());
                }
            }
        });
    }

    /** Очищает все данные. Используется только в тестах */
    public void clear() {
        byChatId.clear();
        byUrl.clear();
    }
}
