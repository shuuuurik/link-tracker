package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class SqlSubscriptionRepository implements SubscriptionRepository {

    private final JdbcClient jdbcClient;
    private final JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE = """
        SELECT s.id AS subscription_id, s.chat_id, l.id AS link_id, l.url, l.last_updated_at, st.tag
        FROM subscriptions s
        JOIN links l ON l.id = s.link_id
        LEFT JOIN subscription_tags st ON st.subscription_id = s.id
        """;

    private static final ResultSetExtractor<List<Subscription>> EXTRACTOR = rs -> {
        Map<Long, Subscription.SubscriptionBuilder> builders = new LinkedHashMap<>();
        Map<Long, List<String>> tagsMap = new LinkedHashMap<>();

        while (rs.next()) {
            long id = rs.getLong("subscription_id");

            if (!builders.containsKey(id)) {
                OffsetDateTime lastUpdatedAt = rs.getObject("last_updated_at", OffsetDateTime.class);

                builders.put(
                        id,
                        Subscription.builder()
                                .id(id)
                                .chatId(rs.getLong("chat_id"))
                                .trackedUrl(TrackedUrl.builder()
                                        .id(rs.getLong("link_id"))
                                        .url(rs.getString("url"))
                                        .lastUpdatedAt(lastUpdatedAt)
                                        .build()));
            }

            tagsMap.computeIfAbsent(id, _ -> new ArrayList<>());

            String tag = rs.getString("tag");
            if (tag != null) {
                tagsMap.get(id).add(tag);
            }
        }

        return builders.entrySet().stream()
                .map(e -> e.getValue().tags(tagsMap.get(e.getKey())).build())
                .toList();
    };

    @Override
    @Transactional // INSERT в subscriptions + INSERT в subscription_tags
    public Subscription save(long chatId, TrackedUrl trackedUrl, List<String> tags) {
        Long subId = jdbcClient
                .sql("""
                    INSERT INTO subscriptions(chat_id, link_id)
                    VALUES (:chatId, :linkId)
                    RETURNING id
                    """)
                .param("chatId", chatId)
                .param("linkId", trackedUrl.id())
                .query(Long.class)
                .single();

        tags = tags == null ? List.of() : tags;
        for (String tag : tags) {
            jdbcClient
                    .sql("INSERT INTO subscription_tags(subscription_id, tag) VALUES (:subId, :tag)")
                    .param("subId", subId)
                    .param("tag", tag)
                    .update();
        }

        return Subscription.builder()
                .id(subId)
                .chatId(chatId)
                .trackedUrl(trackedUrl)
                .tags(List.copyOf(tags))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Subscription> findByChatIdAndUrl(long chatId, String url) {
        String sql = SELECT_BASE + "WHERE s.chat_id = ? AND l.url = ?";
        List<Subscription> result = jdbcTemplate.query(sql, EXTRACTOR, chatId, url);
        return result == null || result.isEmpty() ? Optional.empty() : Optional.of(result.getFirst());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Subscription> findAllByChatId(long chatId) {
        String sql = SELECT_BASE + "WHERE s.chat_id = ?";
        List<Subscription> result = jdbcTemplate.query(sql, EXTRACTOR, chatId);
        return result != null ? result : List.of();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Subscription> findAllByChatIdAndTag(long chatId, String tag) {
        if (tag == null) {
            return findAllByChatId(chatId);
        }

        String sql = """
            SELECT s.id, s.chat_id, l.id AS link_id, l.url, l.last_updated_at, st.tag
            FROM subscriptions s
            JOIN links l ON l.id = s.link_id
            LEFT JOIN subscription_tags st ON st.subscription_id = s.id
            WHERE s.chat_id = ?
              AND s.id IN (
                  SELECT subscription_id
                  FROM subscription_tags
                  WHERE tag = ?
              )
            """;

        List<Subscription> result = jdbcTemplate.query(sql, EXTRACTOR, chatId, tag);
        return result != null ? result : List.of();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Subscription> findAllByUrl(String url) {
        String sql = SELECT_BASE + "WHERE l.url = ?";
        List<Subscription> result = jdbcTemplate.query(sql, EXTRACTOR, url);
        return result != null ? result : List.of();
    }

    @Override
    @Transactional
    public Optional<Subscription> deleteByChatIdAndUrl(long chatId, String url) {
        Optional<Subscription> existing = findByChatIdAndUrl(chatId, url);
        if (existing.isEmpty()) return Optional.empty();

        jdbcClient.sql("""
            DELETE FROM subscriptions
            WHERE chat_id = :chatId
              AND link_id = (SELECT id FROM links WHERE url = :url)
            """).param("chatId", chatId).param("url", url).update();
        // ON DELETE CASCADE удалит subscription_tags
        return existing;
    }

    @Override
    @Transactional
    public void deleteAllByChatId(long chatId) {
        jdbcClient
                .sql("DELETE FROM subscriptions WHERE chat_id = :chatId")
                .param("chatId", chatId)
                .update();
    }
}
