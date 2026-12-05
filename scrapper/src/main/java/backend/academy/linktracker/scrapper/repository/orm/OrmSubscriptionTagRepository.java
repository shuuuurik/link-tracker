package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.repository.SubscriptionTagRepository;
import backend.academy.linktracker.scrapper.repository.orm.entity.Subscription;
import backend.academy.linktracker.scrapper.repository.orm.entity.SubscriptionTag;
import backend.academy.linktracker.scrapper.repository.orm.jpa.SubscriptionTagJpaRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class OrmSubscriptionTagRepository implements SubscriptionTagRepository {

    private final SubscriptionTagJpaRepository subscriptionJpaRepo;

    @Override
    @Transactional
    public void addTag(long subscriptionId, String tag) {
        if (!subscriptionJpaRepo.existsBySubscriptionIdAndTag(subscriptionId, tag)) {
            Subscription subscription = new Subscription();
            subscription.setId(subscriptionId);

            SubscriptionTag entity = new SubscriptionTag();
            entity.setSubscription(subscription);
            entity.setTag(tag);

            subscriptionJpaRepo.save(entity);
        }
    }

    @Override
    @Transactional
    public boolean removeTag(long subscriptionId, String tag) {
        if (!subscriptionJpaRepo.existsBySubscriptionIdAndTag(subscriptionId, tag)) {
            return false;
        }
        subscriptionJpaRepo.deleteBySubscriptionIdAndTag(subscriptionId, tag);
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findTagsBySubscriptionId(long subscriptionId) {
        return subscriptionJpaRepo.findAllBySubscriptionId(subscriptionId).stream()
                .map(SubscriptionTag::getTag)
                .sorted()
                .toList();
    }

    @Override
    public void removeAllTags(long subscriptionId) {
        subscriptionJpaRepo.deleteAllBySubscriptionId(subscriptionId);
    }
}
