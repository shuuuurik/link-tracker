package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.SubscriptionTagRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class SqlSubscriptionTagRepository implements SubscriptionTagRepository {

    private final JdbcClient jdbcClient;

    @Override
    @Transactional
    public void addTag(long subscriptionId, String tag) {
        jdbcClient.sql("""
            INSERT INTO subscription_tags(subscription_id, tag)
            VALUES (:subId, :tag)
            ON CONFLICT DO NOTHING
            """).param("subId", subscriptionId).param("tag", tag).update();
    }

    @Override
    @Transactional
    public boolean removeTag(long subscriptionId, String tag) {
        int affected = jdbcClient
                .sql("""
            DELETE FROM subscription_tags
            WHERE subscription_id = :subId AND tag = :tag
            """)
                .param("subId", subscriptionId)
                .param("tag", tag)
                .update();
        return affected > 0;
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findTagsBySubscriptionId(long subscriptionId) {
        return jdbcClient
                .sql("""
            SELECT tag FROM subscription_tags
            WHERE subscription_id = :subId
            ORDER BY tag
            """)
                .param("subId", subscriptionId)
                .query(String.class)
                .list();
    }

    @Override
    public void removeAllTags(long subscriptionId) {
        jdbcClient
                .sql("DELETE FROM subscription_tags WHERE subscription_id = :subId")
                .param("subId", subscriptionId)
                .update();
    }
}
