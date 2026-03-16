package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.TgChatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class SqlTgChatRepository implements TgChatRepository {

    private final JdbcClient jdbcClient;

    @Override
    @Transactional
    public void save(long chatId) {
        jdbcClient.sql("INSERT INTO chats(id) VALUES (:id)").param("id", chatId).update();
        // Если chatId уже существует - БД бросит DataIntegrityViolationException
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(long chatId) {
        return jdbcClient.sql("""
        SELECT EXISTS(
            SELECT 1 FROM chats WHERE id = :id
        )
        """).param("id", chatId).query(Boolean.class).single();
    }

    @Override
    @Transactional
    public void delete(long chatId) {
        jdbcClient.sql("DELETE FROM chats WHERE id = :id").param("id", chatId).update();
    }
}
