package backend.academy.linktracker.scrapper.repository;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.scrapper.entity.Subscription;
import backend.academy.linktracker.scrapper.entity.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.inmemory.InMemorySubscriptionRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Тесты для {@link InMemorySubscriptionRepository} */
public class InMemorySubscriptionRepositoryTest {

    InMemorySubscriptionRepository repository;

    TrackedUrl url1;
    TrackedUrl url2;

    @BeforeEach
    void setUp() {
        repository = new InMemorySubscriptionRepository();
        url1 = new TrackedUrl(1L, "https://github.com/x/y", null);
        url2 = new TrackedUrl(2L, "https://github.com/a/b", null);
    }

    @Test
    void save_createsSubscriptionWithId() {
        Subscription sub = repository.save(1L, url1, List.of("work"));

        assertThat(sub.id()).isNotNull();
        assertThat(sub.chatId()).isEqualTo(1L);
        assertThat(sub.trackedUrl().url()).isEqualTo(url1.url());
        assertThat(sub.tags()).containsExactly("work");
    }

    @Test
    void findByChatIdAndUrl_existingSubscription_returnsIt() {
        repository.save(1L, url1, List.of());

        assertThat(repository.findByChatIdAndUrl(1L, url1.url())).isPresent();
    }

    @Test
    void findByChatIdAndUrl_wrongChat_returnsEmpty() {
        repository.save(1L, url1, List.of());

        // Подписка принадлежит чату 1, ищем от чата 2
        assertThat(repository.findByChatIdAndUrl(2L, url1.url())).isEmpty();
    }

    @Test
    void findAllByChatId_returnsOnlyOwnSubscriptions() {
        repository.save(1L, url1, List.of());
        repository.save(2L, url2, List.of()); // другой чат

        List<Subscription> result = repository.findAllByChatId(1L);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().trackedUrl().url()).isEqualTo(url1.url());
    }

    @Test
    void findAllByChatId_unknownChat_returnsEmptyList() {
        assertThat(repository.findAllByChatId(999L)).isEmpty();
    }

    @Test
    void findAllByUrl_returnsAllChatsForUrl() {
        // Два разных чата подписаны на один URL
        repository.save(1L, url1, List.of("tag1"));
        repository.save(2L, url1, List.of("tag2"));

        List<Subscription> result = repository.findAllByUrl(url1.url());

        assertThat(result).hasSize(2);
        assertThat(result.stream().map(Subscription::chatId)).containsExactlyInAnyOrder(1L, 2L);
    }

    @Test
    void findAllByUrl_unknownUrl_returnsEmptyList() {
        assertThat(repository.findAllByUrl("https://github.com/a/b/c")).isEmpty();
    }

    @Test
    void deleteByChatIdAndUrl_removesFromBothIndexes() {
        repository.save(1L, url1, List.of());
        repository.save(2L, url1, List.of()); // второй чат остаётся

        Optional<Subscription> deleted = repository.deleteByChatIdAndUrl(1L, url1.url());

        // Подписка чата 1 удалена
        assertThat(deleted).isPresent();
        assertThat(repository.findByChatIdAndUrl(1L, url1.url())).isEmpty();

        // Подписка чата 2 сохранилась, URL ещё присутствует в findAllByUrl
        assertThat(repository.findAllByUrl(url1.url())).hasSize(1);
    }

    @Test
    void deleteByChatIdAndUrl_nonExistentSubscription_returnsEmpty() {
        assertThat(repository.deleteByChatIdAndUrl(1L, url1.url())).isEmpty();
    }

    @Test
    void deleteAllByChatId_removesAllSubscriptionsOfChat() {
        repository.save(1L, url1, List.of());
        repository.save(1L, url2, List.of());
        repository.save(2L, url1, List.of()); // другой чат

        repository.deleteAllByChatId(1L);

        assertThat(repository.findAllByChatId(1L)).isEmpty();
        // Подписка чата 2 на url1 сохранилась
        assertThat(repository.findAllByUrl(url1.url())).hasSize(1);
    }
}
