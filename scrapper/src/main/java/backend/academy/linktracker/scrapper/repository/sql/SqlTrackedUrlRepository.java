package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class SqlTrackedUrlRepository implements TrackedUrlRepository {

    private final JdbcClient jdbcClient;

    private final RowMapper<TrackedUrl> mapper = (rs, _) -> {
        Long id = rs.getLong("id");
        String url = rs.getString("url");
        OffsetDateTime lastUpdatedAt = rs.getObject("last_updated_at", OffsetDateTime.class);

        return TrackedUrl.builder().id(id).url(url).lastUpdatedAt(lastUpdatedAt).build();
    };

    @Override
    @Transactional(readOnly = true)
    public List<String> findAllUrls() {
        return jdbcClient.sql("SELECT url FROM links").query(String.class).list();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findAllUrlsPaged(int limit, int offset) {
        return jdbcClient
                .sql("SELECT url FROM links ORDER BY id LIMIT :limit OFFSET :offset")
                .param("limit", limit)
                .param("offset", offset)
                .query(String.class)
                .list();
    }

    @Override
    @Transactional(readOnly = true)
    public long countAllUrls() {
        return jdbcClient.sql("SELECT COUNT(*) FROM links").query(Long.class).single();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TrackedUrl> findByUrl(String url) {
        return jdbcClient
                .sql("SELECT id, url, last_updated_at FROM links WHERE url = :url")
                .param("url", url)
                .query(mapper)
                .optional();
    }

    @Override
    @Transactional
    public TrackedUrl getOrCreate(String url) {
        return jdbcClient.sql("""
            INSERT INTO links(url)
            VALUES (:url)
            ON CONFLICT (url) DO UPDATE
            SET url = EXCLUDED.url
            RETURNING id, url, last_updated_at
            """).param("url", url).query(mapper).single();
    }

    @Override
    @Transactional
    public void updateLastUpdated(String url, OffsetDateTime lastUpdatedAt) {
        jdbcClient
                .sql("UPDATE links SET last_updated_at = :ts WHERE url = :url")
                .param("ts", lastUpdatedAt)
                .param("url", url)
                .update();
    }
}
