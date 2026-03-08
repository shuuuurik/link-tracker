package backend.academy.linktracker.scrapper.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import backend.academy.linktracker.scrapper.dto.AddLinkRequest;
import backend.academy.linktracker.scrapper.dto.LinkResponse;
import backend.academy.linktracker.scrapper.dto.RemoveLinkRequest;
import backend.academy.linktracker.scrapper.entity.Subscription;
import backend.academy.linktracker.scrapper.entity.TrackedUrl;
import backend.academy.linktracker.scrapper.exception.ChatNotFoundException;
import backend.academy.linktracker.scrapper.exception.LinkAlreadyTrackedException;
import backend.academy.linktracker.scrapper.exception.LinkNotFoundException;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TgChatRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Тесты для {@link LinkService} */
@ExtendWith(MockitoExtension.class)
public class LinkServiceTest {

    @Mock
    SubscriptionRepository subscriptionRepository;

    @Mock
    TrackedUrlRepository trackedUrlRepository;

    @Mock
    TgChatRepository chatRepository;

    @InjectMocks
    LinkService linkService;

    private static final String URL = "https://github.com/x/y";
    private static final TrackedUrl TRACKED_URL = new TrackedUrl(1L, URL, null);

    private Subscription subscription(long chatId) {
        return new Subscription(10L, chatId, TRACKED_URL, List.of("tag"));
    }

    @Test
    void addLink_chatNotExists_throwsChatNotFoundException() {
        when(chatRepository.exists(1L)).thenReturn(false);

        assertThatThrownBy(() -> linkService.addLink(1L, new AddLinkRequest(URL, List.of())))
                .isInstanceOf(ChatNotFoundException.class);

        verifyNoInteractions(subscriptionRepository, trackedUrlRepository);
    }

    @Test
    void addLink_alreadySubscribed_throwsLinkAlreadyTrackedException() {
        when(chatRepository.exists(1L)).thenReturn(true);
        when(subscriptionRepository.findByChatIdAndUrl(1L, URL)).thenReturn(Optional.of(subscription(1L)));

        assertThatThrownBy(() -> linkService.addLink(1L, new AddLinkRequest(URL, List.of())))
                .isInstanceOf(LinkAlreadyTrackedException.class);

        verifyNoInteractions(trackedUrlRepository);
    }

    @Test
    void addLink_newSubscription_createsTrackedUrlAndSubscription() {
        when(chatRepository.exists(1L)).thenReturn(true);
        when(subscriptionRepository.findByChatIdAndUrl(1L, URL)).thenReturn(Optional.empty());
        when(trackedUrlRepository.getOrCreate(URL)).thenReturn(TRACKED_URL);
        when(subscriptionRepository.save(eq(1L), eq(TRACKED_URL), any())).thenReturn(subscription(1L));

        LinkResponse response = linkService.addLink(1L, new AddLinkRequest(URL, List.of("tag")));

        assertThat(response.url().toString()).isEqualTo(URL);
        // URL создан или переиспользован
        verify(trackedUrlRepository).getOrCreate(URL);
        verify(subscriptionRepository).save(eq(1L), eq(TRACKED_URL), any());
    }

    @Test
    void addLink_secondChatSameUrl_reusesExistingTrackedUrl() {
        // Чат 2 подписывается на URL который уже отслеживает чат 1.
        // getOrCreate должен вернуть существующий TrackedUrl, а не создавать новый
        when(chatRepository.exists(2L)).thenReturn(true);
        when(subscriptionRepository.findByChatIdAndUrl(2L, URL)).thenReturn(Optional.empty());
        when(trackedUrlRepository.getOrCreate(URL)).thenReturn(TRACKED_URL);
        when(subscriptionRepository.save(eq(2L), eq(TRACKED_URL), any()))
                .thenReturn(new Subscription(11L, 2L, TRACKED_URL, List.of()));

        linkService.addLink(2L, new AddLinkRequest(URL, List.of()));

        // getOrCreate вызван ровно один раз — не создаёт дубль
        verify(trackedUrlRepository, times(1)).getOrCreate(URL);
    }

    @Test
    void removeLink_subscriptionNotFound_throwsLinkNotFoundException() {
        when(chatRepository.exists(1L)).thenReturn(true);
        when(subscriptionRepository.deleteByChatIdAndUrl(1L, URL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> linkService.removeLink(1L, new RemoveLinkRequest(URL)))
                .isInstanceOf(LinkNotFoundException.class);
    }

    @Test
    void getLinks_chatNotExists_throwsChatNotFoundException() {
        when(chatRepository.exists(99L)).thenReturn(false);

        assertThatThrownBy(() -> linkService.getLinks(99L)).isInstanceOf(ChatNotFoundException.class);
    }

    @Test
    void getLinks_returnsAllSubscriptions() {
        when(chatRepository.exists(1L)).thenReturn(true);
        when(subscriptionRepository.findAllByChatId(1L)).thenReturn(List.of(subscription(1L)));

        var response = linkService.getLinks(1L);

        assertThat(response.links()).hasSize(1);
        assertThat(response.links().getFirst().url().toString()).isEqualTo(URL);
    }
}
