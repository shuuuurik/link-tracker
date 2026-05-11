package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import backend.academy.linktracker.scrapper.repository.orm.entity.Link;
import backend.academy.linktracker.scrapper.repository.orm.jpa.LinkJpaRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class OrmTrackedUrlRepository implements TrackedUrlRepository {

    private final LinkJpaRepository linkJpaRepo;

    @Override
    @Transactional(readOnly = true)
    public List<String> findAllUrls() {
        return linkJpaRepo.findAllUrls();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findAllUrlsPaged(int limit, int offset) {
        Pageable pageable = PageRequest.of(offset / limit, limit);
        return linkJpaRepo.findAllUrlsPaged(pageable);
    }

    @Override
    public long countAllUrls() {
        return linkJpaRepo.count();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TrackedUrl> findByUrl(String url) {
        return linkJpaRepo.findByUrl(url).map(this::toDomain);
    }

    @Override
    @Transactional
    public TrackedUrl getOrCreate(String url) {
        return linkJpaRepo.findByUrl(url).map(this::toDomain).orElseGet(() -> {
            try {
                return toDomain(linkJpaRepo.save(Link.builder().url(url).build()));
            } catch (DataIntegrityViolationException e) {
                return toDomain(linkJpaRepo.findByUrl(url).orElseThrow());
            }
        });
    }

    @Override
    @Transactional
    public void updateLastUpdated(String url, OffsetDateTime lastUpdatedAt) {
        linkJpaRepo.findByUrl(url).ifPresent(entity -> {
            entity.setLastUpdatedAt(lastUpdatedAt);
        });
    }

    private TrackedUrl toDomain(Link l) {
        return TrackedUrl.builder()
                .id(l.getId())
                .url(l.getUrl())
                .lastUpdatedAt(l.getLastUpdatedAt())
                .build();
    }
}
