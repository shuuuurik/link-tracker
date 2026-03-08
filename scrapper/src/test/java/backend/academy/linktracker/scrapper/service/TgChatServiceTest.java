package backend.academy.linktracker.scrapper.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.academy.linktracker.scrapper.exception.ChatAlreadyExistsException;
import backend.academy.linktracker.scrapper.exception.ChatNotFoundException;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TgChatRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Тесты для {@link TgChatService} */
@ExtendWith(MockitoExtension.class)
public class TgChatServiceTest {

    @Mock
    TgChatRepository chatRepository;

    @Mock
    SubscriptionRepository subscriptionRepository;

    @InjectMocks
    TgChatService chatService;

    @Test
    void register_newChat_savesCalled() {
        when(chatRepository.exists(1L)).thenReturn(false);

        chatService.register(1L);

        verify(chatRepository).save(1L);
    }

    @Test
    void register_existingChat_throwsChatAlreadyExistsException() {
        when(chatRepository.exists(1L)).thenReturn(true);

        assertThatThrownBy(() -> chatService.register(1L)).isInstanceOf(ChatAlreadyExistsException.class);
    }

    @Test
    void delete_existingChat_deletesSubscriptionsAndChat() {
        when(chatRepository.exists(1L)).thenReturn(true);

        chatService.delete(1L);

        verify(subscriptionRepository).deleteAllByChatId(1L);
        verify(chatRepository).delete(1L);
    }

    @Test
    void delete_nonExistingChat_throwsChatNotFoundException() {
        when(chatRepository.exists(1L)).thenReturn(false);

        assertThatThrownBy(() -> chatService.delete(1L)).isInstanceOf(ChatNotFoundException.class);
    }

    @Test
    void delete_chatWithSubscriptions_deletesSubscriptionsRegardlessOfCount() {
        // Наличие или отсутствие подписок не влияет на логику удаления — deleteAllByChatId вызывается в любом случае
        when(chatRepository.exists(1L)).thenReturn(true);

        chatService.delete(1L);

        verify(subscriptionRepository).deleteAllByChatId(1L);
    }
}
