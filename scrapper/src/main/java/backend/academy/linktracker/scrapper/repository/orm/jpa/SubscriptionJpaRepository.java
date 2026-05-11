package backend.academy.linktracker.scrapper.repository.orm.jpa;

import backend.academy.linktracker.scrapper.repository.orm.entity.Subscription;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SubscriptionJpaRepository extends JpaRepository<Subscription, Long> {
    @Query("""
        select distinct s
        from Subscription s
        join fetch s.link
        left join fetch s.tags
        where s.chatId = :chatId
        """)
    List<Subscription> findAllByChatId(Long chatId);

    @Query("""
        select distinct s
        from Subscription s
        join fetch s.link
        left join fetch s.tags
        where s.chatId = :chatId
          and exists (
              select 1 from SubscriptionTag t
              where t.subscription = s and t.tag = :tag
          )
        """)
    List<Subscription> findAllByChatIdAndTag(Long chatId, String tag);

    @Query("""
        select distinct s
        from Subscription s
        join fetch s.link
        left join fetch s.tags
        join s.link l
        where l.url = :url
        """)
    List<Subscription> findAllByLinkUrl(String url);

    @Query("""
        select distinct s
        from Subscription s
        join fetch s.link
        left join fetch s.tags
        join s.link l
        where s.chatId = :chatId and l.url = :url
        """)
    Optional<Subscription> findByChatIdAndLinkUrl(Long chatId, String url);

    @Modifying
    @Query("delete from Subscription s where s.chatId = :chatId")
    void deleteAllByChatId(Long chatId);
}
