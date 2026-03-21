package backend.academy.linktracker.scrapper.repository;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.scrapper.model.TrackedUrl;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

public abstract class AbstractTrackedUrlRepositoryTest extends AbstractRepositoryTest {

    @Autowired
    protected TrackedUrlRepository trackedUrlRepo;

    private static final String URL = "https://github.com/user/repo";

    @Test
    void getOrCreate_newUrl_returnsWithId() {
        TrackedUrl result = trackedUrlRepo.getOrCreate(URL);

        assertThat(result.id()).isNotNull();
        assertThat(result.url()).isEqualTo(URL);
        assertThat(result.lastUpdatedAt()).isNull(); // null при первичном сохранении
    }

    @Test
    void getOrCreate_sameUrlTwice_returnsSameId() {
        TrackedUrl first = trackedUrlRepo.getOrCreate(URL);
        TrackedUrl second = trackedUrlRepo.getOrCreate(URL);

        assertThat(first.id()).isEqualTo(second.id());
    }

    @Test
    void findByUrl_existingUrl_returnsRecord() {
        trackedUrlRepo.getOrCreate(URL);

        assertThat(trackedUrlRepo.findByUrl(URL)).isPresent();
    }

    @Test
    void findByUrl_unknownUrl_returnsEmpty() {
        assertThat(trackedUrlRepo.findByUrl("https://unknown.com")).isEmpty();
    }

    @Test
    void updateLastUpdated_setsDate() {
        trackedUrlRepo.getOrCreate(URL);
        OffsetDateTime date = OffsetDateTime.of(2026, 3, 21, 15, 0, 0, 0, ZoneOffset.UTC);

        trackedUrlRepo.updateLastUpdated(URL, date);

        OffsetDateTime stored =
                trackedUrlRepo.findByUrl(URL).map(TrackedUrl::lastUpdatedAt).orElseThrow();

        assertThat(stored.toInstant()).isEqualTo(date.toInstant());
    }

    @Test
    void findAllUrls_multipleUrls_returnsAll() {
        trackedUrlRepo.getOrCreate("https://github.com/a/b");
        trackedUrlRepo.getOrCreate("https://stackoverflow.com/questions/1");

        assertThat(trackedUrlRepo.findAllUrls())
                .contains("https://github.com/a/b", "https://stackoverflow.com/questions/1");
    }
}
