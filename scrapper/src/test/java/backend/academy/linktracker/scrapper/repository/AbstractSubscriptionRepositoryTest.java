package backend.academy.linktracker.scrapper.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

public abstract class AbstractSubscriptionRepositoryTest extends AbstractRepositoryTest {

    @Autowired
    protected SubscriptionRepository subscriptionRepo;

    @Autowired
    protected TrackedUrlRepository trackedUrlRepo;

    @Autowired
    protected TgChatRepository chatRepo;

    private static final long CHAT_1 = 1L;
    private static final long CHAT_2 = 2L;
    private static final String GITHUB_URL = "https://github.com/user/repo";
    private static final String SO_URL = "https://stackoverflow.com/questions/12345";

    @BeforeEach
    void setUp() {
        chatRepo.save(CHAT_1);
        chatRepo.save(CHAT_2);
    }

    @Test
    void save_newSubscription_persistedWithTags() {
        TrackedUrl url = trackedUrlRepo.getOrCreate(GITHUB_URL);

        Subscription saved = subscriptionRepo.save(CHAT_1, url, List.of("work", "java"));

        assertThat(saved.id()).isNotNull();
        assertThat(saved.chatId()).isEqualTo(CHAT_1);
        assertThat(saved.trackedUrl().url()).isEqualTo(GITHUB_URL);
        assertThat(saved.tags()).containsExactlyInAnyOrder("work", "java");
    }

    @Test
    void save_withEmptyTags_persistsSubscriptionWithoutTags() {
        TrackedUrl url = trackedUrlRepo.getOrCreate(GITHUB_URL);

        Subscription saved = subscriptionRepo.save(CHAT_1, url, List.of());

        assertThat(saved.tags()).isEmpty();
    }

    @Test
    void save_duplicateSubscription_throwsException() {
        TrackedUrl url = trackedUrlRepo.getOrCreate(GITHUB_URL);
        subscriptionRepo.save(CHAT_1, url, List.of());

        // UNIQUE(chat_id, link_id) нарушен
        assertThatThrownBy(() -> subscriptionRepo.save(CHAT_1, url, List.of())).isInstanceOf(Exception.class);
    }

    @Test
    void findByChatIdAndUrl_existingSubscription_returnsIt() {
        TrackedUrl url = trackedUrlRepo.getOrCreate(GITHUB_URL);
        subscriptionRepo.save(CHAT_1, url, List.of("tag1"));

        Optional<Subscription> found = subscriptionRepo.findByChatIdAndUrl(CHAT_1, GITHUB_URL);

        assertThat(found).isPresent();
        assertThat(found.get().tags()).containsExactly("tag1");
    }

    @Test
    void findByChatIdAndUrl_wrongChat_returnsEmpty() {
        TrackedUrl url = trackedUrlRepo.getOrCreate(GITHUB_URL);
        subscriptionRepo.save(CHAT_1, url, List.of());

        // Чат 2 не подписывался
        assertThat(subscriptionRepo.findByChatIdAndUrl(CHAT_2, GITHUB_URL)).isEmpty();
    }

    @Test
    void findAllByChatId_returnsOnlyOwnSubscriptions() {
        TrackedUrl url1 = trackedUrlRepo.getOrCreate(GITHUB_URL);
        TrackedUrl url2 = trackedUrlRepo.getOrCreate(SO_URL);
        subscriptionRepo.save(CHAT_1, url1, List.of("work"));
        subscriptionRepo.save(CHAT_1, url2, List.of("java"));
        subscriptionRepo.save(CHAT_2, url1, List.of("personal")); // другой чат

        List<Subscription> chat1Subs = subscriptionRepo.findAllByChatId(CHAT_1);

        assertThat(chat1Subs).hasSize(2);
        assertThat(chat1Subs).extracting(s -> s.trackedUrl().url()).containsExactlyInAnyOrder(GITHUB_URL, SO_URL);
    }

    @Test
    void findAllByUrl_returnsAllSubscribedChats() {
        TrackedUrl url = trackedUrlRepo.getOrCreate(GITHUB_URL);
        subscriptionRepo.save(CHAT_1, url, List.of("tag1"));
        subscriptionRepo.save(CHAT_2, url, List.of("tag2"));

        List<Subscription> subs = subscriptionRepo.findAllByUrl(GITHUB_URL);

        assertThat(subs).hasSize(2);
        assertThat(subs).extracting(Subscription::chatId).containsExactlyInAnyOrder(CHAT_1, CHAT_2);
    }

    @Test
    void deleteByChatIdAndUrl_existingSubscription_removesIt() {
        TrackedUrl url = trackedUrlRepo.getOrCreate(GITHUB_URL);
        subscriptionRepo.save(CHAT_1, url, List.of("work"));

        Optional<Subscription> deleted = subscriptionRepo.deleteByChatIdAndUrl(CHAT_1, GITHUB_URL);

        assertThat(deleted).isPresent();
        assertThat(subscriptionRepo.findByChatIdAndUrl(CHAT_1, GITHUB_URL)).isEmpty();
    }

    @Test
    void deleteByChatIdAndUrl_isolatedToChat() {
        // Удаление подписки чата 1 не затрагивает чат 2
        TrackedUrl url = trackedUrlRepo.getOrCreate(GITHUB_URL);
        subscriptionRepo.save(CHAT_1, url, List.of());
        subscriptionRepo.save(CHAT_2, url, List.of());

        subscriptionRepo.deleteByChatIdAndUrl(CHAT_1, GITHUB_URL);

        assertThat(subscriptionRepo.findByChatIdAndUrl(CHAT_2, GITHUB_URL)).isPresent();
    }

    @Test
    void deleteByChatIdAndUrl_nonExistent_returnsEmpty() {
        assertThat(subscriptionRepo.deleteByChatIdAndUrl(CHAT_1, GITHUB_URL)).isEmpty();
    }

    @Test
    void deleteAllByChatId_removesAllSubscriptionsOfChat() {
        TrackedUrl url1 = trackedUrlRepo.getOrCreate(GITHUB_URL);
        TrackedUrl url2 = trackedUrlRepo.getOrCreate(SO_URL);
        subscriptionRepo.save(CHAT_1, url1, List.of());
        subscriptionRepo.save(CHAT_1, url2, List.of());
        subscriptionRepo.save(CHAT_2, url1, List.of()); // чужая подписка

        subscriptionRepo.deleteAllByChatId(CHAT_1);

        assertThat(subscriptionRepo.findAllByChatId(CHAT_1)).isEmpty();
        // Подписка чата 2 сохранилась
        assertThat(subscriptionRepo.findByChatIdAndUrl(CHAT_2, GITHUB_URL)).isPresent();
    }
}
