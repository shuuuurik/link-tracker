package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.repository.TgChatRepository;
import backend.academy.linktracker.scrapper.repository.orm.entity.Chat;
import backend.academy.linktracker.scrapper.repository.orm.jpa.ChatJpaRepository;
import jakarta.persistence.EntityManager;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class OrmTgChatRepository implements TgChatRepository {

    private final ChatJpaRepository chatJpaRepo;
    private final EntityManager entityManager;

    @Override
    @Transactional
    public void save(long chatId) {
        entityManager.persist(new Chat(chatId, OffsetDateTime.now()));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(long chatId) {
        return chatJpaRepo.existsById(chatId);
    }

    @Override
    @Transactional
    public void delete(long chatId) {
        chatJpaRepo.deleteById(chatId);
    }
}
