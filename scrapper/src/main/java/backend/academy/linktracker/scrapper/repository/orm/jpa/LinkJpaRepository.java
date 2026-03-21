package backend.academy.linktracker.scrapper.repository.orm.jpa;

import backend.academy.linktracker.scrapper.repository.orm.entity.Link;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LinkJpaRepository extends JpaRepository<Link, Long> {
    Optional<Link> findByUrl(String url);

    @Query("select l.url from Link l")
    List<String> findAllUrls();

    @Query("select l.url from Link l order by l.id")
    List<String> findAllUrlsPaged(Pageable pageable);
}
