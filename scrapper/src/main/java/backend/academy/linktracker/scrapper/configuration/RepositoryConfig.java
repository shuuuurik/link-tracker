package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.SubscriptionTagRepository;
import backend.academy.linktracker.scrapper.repository.TgChatRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.repository.orm.OrmSubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.orm.OrmSubscriptionTagRepository;
import backend.academy.linktracker.scrapper.repository.orm.OrmTgChatRepository;
import backend.academy.linktracker.scrapper.repository.orm.OrmTrackedUrlRepository;
import backend.academy.linktracker.scrapper.repository.orm.jpa.ChatJpaRepository;
import backend.academy.linktracker.scrapper.repository.orm.jpa.LinkJpaRepository;
import backend.academy.linktracker.scrapper.repository.orm.jpa.SubscriptionJpaRepository;
import backend.academy.linktracker.scrapper.repository.orm.jpa.SubscriptionTagJpaRepository;
import backend.academy.linktracker.scrapper.repository.sql.SqlSubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.sql.SqlSubscriptionTagRepository;
import backend.academy.linktracker.scrapper.repository.sql.SqlTgChatRepository;
import backend.academy.linktracker.scrapper.repository.sql.SqlTrackedUrlRepository;
import jakarta.persistence.EntityManager;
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
    @ConditionalOnProperty(name = "app.access-type", havingValue = "ORM")
    public TgChatRepository ormTgChatRepository(ChatJpaRepository chatJpaRepo, EntityManager entityManager) {
        return new OrmTgChatRepository(chatJpaRepo, entityManager);
    }

    @Bean
    @ConditionalOnProperty(name = "app.access-type", havingValue = "SQL")
    public TrackedUrlRepository sqlTrackedUrlRepository(JdbcClient jdbcClient) {
        return new SqlTrackedUrlRepository(jdbcClient);
    }

    @Bean
    @ConditionalOnProperty(name = "app.access-type", havingValue = "ORM")
    public TrackedUrlRepository ormTrackedUrlRepository(LinkJpaRepository linkJpaRepo) {
        return new OrmTrackedUrlRepository(linkJpaRepo);
    }

    @Bean
    @ConditionalOnProperty(name = "app.access-type", havingValue = "SQL")
    public SubscriptionRepository sqlSubscriptionRepository(JdbcClient jdbcClient, JdbcTemplate jdbcTemplate) {
        return new SqlSubscriptionRepository(jdbcClient, jdbcTemplate);
    }

    @Bean
    @ConditionalOnProperty(name = "app.access-type", havingValue = "ORM")
    public SubscriptionRepository ormSubscriptionRepository(
            SubscriptionJpaRepository subscriptionJpaRepo, LinkJpaRepository linkJpaRepo) {
        return new OrmSubscriptionRepository(subscriptionJpaRepo, linkJpaRepo);
    }

    @Bean
    @ConditionalOnProperty(name = "app.access-type", havingValue = "SQL")
    public SubscriptionTagRepository sqlSubscriptionTagRepository(JdbcClient jdbcClient) {
        return new SqlSubscriptionTagRepository(jdbcClient);
    }

    @Bean
    @ConditionalOnProperty(name = "app.access-type", havingValue = "ORM")
    public SubscriptionTagRepository ormSubscriptionTagRepository(SubscriptionTagJpaRepository jpaRepo) {
        return new OrmSubscriptionTagRepository(jpaRepo);
    }
}
