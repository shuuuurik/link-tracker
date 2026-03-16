package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TgChatRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.repository.sql.SqlSubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.sql.SqlTgChatRepository;
import backend.academy.linktracker.scrapper.repository.sql.SqlTrackedUrlRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration
public class RepositoryConfig {

    @Bean
    @ConditionalOnProperty(name = "app.access-type", havingValue = "SQL")
    public TgChatRepository sqlTgChatRepository(JdbcClient jdbcClient) {
        return new SqlTgChatRepository(jdbcClient);
    }

    @Bean
    @ConditionalOnProperty(name = "app.access-type", havingValue = "SQL")
    public TrackedUrlRepository sqlTrackedUrlRepository(JdbcClient jdbcClient) {
        return new SqlTrackedUrlRepository(jdbcClient);
    }

    @Bean
    @ConditionalOnProperty(name = "app.access-type", havingValue = "SQL")
    public SubscriptionRepository sqlSubscriptionRepository(JdbcClient jdbcClient, JdbcTemplate jdbcTemplate) {
        return new SqlSubscriptionRepository(jdbcClient, jdbcTemplate);
    }
}
