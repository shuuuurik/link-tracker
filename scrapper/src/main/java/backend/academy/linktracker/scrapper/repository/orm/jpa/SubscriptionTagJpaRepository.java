package backend.academy.linktracker.scrapper.repository.orm.jpa;

import backend.academy.linktracker.scrapper.repository.orm.entity.SubscriptionTag;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionTagJpaRepository extends JpaRepository<SubscriptionTag, Long> {

    List<SubscriptionTag> findAllBySubscriptionId(long subscriptionId);

    void deleteBySubscriptionIdAndTag(long subscriptionId, String tag);

    boolean existsBySubscriptionIdAndTag(long subscriptionId, String tag);

    void deleteAllBySubscriptionId(long subscriptionId);
}
