package backend.academy.linktracker.scrapper.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

public abstract class AbstractTgChatRepositoryTest extends AbstractRepositoryTest {

    @Autowired
    protected TgChatRepository chatRepository;

    @Test
    void save_newChat_chatExists() {
        chatRepository.save(100L);

        assertThat(chatRepository.exists(100L)).isTrue();
    }

    @Test
    void exists_unknownChat_returnsFalse() {
        assertThat(chatRepository.exists(999L)).isFalse();
    }

    @Test
    void delete_existingChat_chatNoLongerExists() {
        chatRepository.save(300L);
        chatRepository.delete(300L);

        assertThat(chatRepository.exists(300L)).isFalse();
    }

    @Test
    void delete_nonExistentChat_noException() {
        chatRepository.delete(999L);
    }

    @Test
    void save_duplicateChatId_throwsException() {
        chatRepository.save(400L);

        // PRIMARY KEY constraint нарушен
        assertThatThrownBy(() -> chatRepository.save(400L)).isInstanceOf(Exception.class);
    }
}
