package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.orm.entity.Link;
import backend.academy.linktracker.scrapper.repository.orm.entity.Subscription;
import backend.academy.linktracker.scrapper.repository.orm.entity.SubscriptionTag;
import backend.academy.linktracker.scrapper.repository.orm.jpa.LinkJpaRepository;
import backend.academy.linktracker.scrapper.repository.orm.jpa.SubscriptionJpaRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class OrmSubscriptionRepository implements SubscriptionRepository {

    private final SubscriptionJpaRepository subscriptionJpaRepo;
    private final LinkJpaRepository linkJpaRepo;

    @Override
    @Transactional
    public backend.academy.linktracker.scrapper.model.Subscription save(
            long chatId, TrackedUrl trackedUrl, List<String> tags) {
        Link link = linkJpaRepo
                .findByUrl(trackedUrl.url())
                .orElseThrow(() -> new IllegalStateException("Link not found: " + trackedUrl.url()));

        Subscription entity = new Subscription();
        entity.setChatId(chatId);
        entity.setLink(link);

        List<SubscriptionTag> tagEntities = tags.stream()
                .map(tag ->
                        SubscriptionTag.builder().subscription(entity).tag(tag).build())
                .toList();
        entity.setTags(new ArrayList<>(tagEntities));

        Subscription saved = subscriptionJpaRepo.save(entity);
        return toDomain(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<backend.academy.linktracker.scrapper.model.Subscription> findByChatIdAndUrl(
            long chatId, String url) {
        return subscriptionJpaRepo.findByChatIdAndLinkUrl(chatId, url).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<backend.academy.linktracker.scrapper.model.Subscription> findAllByChatId(long chatId) {
        return subscriptionJpaRepo.findAllByChatId(chatId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<backend.academy.linktracker.scrapper.model.Subscription> findAllByChatIdAndTag(
            long chatId, String tag) {
        if (tag == null) {
            return findAllByChatId(chatId);
        }
        return subscriptionJpaRepo.findAllByChatIdAndTag(chatId, tag).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<backend.academy.linktracker.scrapper.model.Subscription> findAllByUrl(String url) {
        return subscriptionJpaRepo.findAllByLinkUrl(url).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public Optional<backend.academy.linktracker.scrapper.model.Subscription> deleteByChatIdAndUrl(
            long chatId, String url) {
        Optional<Subscription> found = subscriptionJpaRepo.findByChatIdAndLinkUrl(chatId, url);
        found.ifPresent(subscriptionJpaRepo::delete);
        return found.map(this::toDomain);
    }

    @Override
    @Transactional
    public void deleteAllByChatId(long chatId) {
        subscriptionJpaRepo.deleteAllByChatId(chatId);
    }

    private backend.academy.linktracker.scrapper.model.Subscription toDomain(Subscription s) {
        List<String> tags = s.getTags().stream().map(SubscriptionTag::getTag).toList();
        return backend.academy.linktracker.scrapper.model.Subscription.builder()
                .id(s.getId())
                .chatId(s.getChatId())
                .trackedUrl(TrackedUrl.builder()
                        .id(s.getLink().getId())
                        .url(s.getLink().getUrl())
                        .lastUpdatedAt(s.getLink().getLastUpdatedAt())
                        .build())
                .tags(tags)
                .build();
    }
}
