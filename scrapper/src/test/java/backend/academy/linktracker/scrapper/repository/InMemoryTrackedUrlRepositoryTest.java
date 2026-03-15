package backend.academy.linktracker.scrapper.repository;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.scrapper.entity.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.inmemory.InMemoryTrackedUrlRepository;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Тесты для {@link InMemoryTrackedUrlRepository} */
public class InMemoryTrackedUrlRepositoryTest {

    InMemoryTrackedUrlRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTrackedUrlRepository();
    }

    @Test
    void getOrCreate_newUrl_createsRecord() {
        TrackedUrl result = repository.getOrCreate("https://github.com/x/y");

        assertThat(result.id()).isNotNull();
        assertThat(result.url()).isEqualTo("https://github.com/x/y");
        // Новая запись создаётся без даты обновления
        assertThat(result.lastUpdatedAt()).isNull();
    }

    @Test
    void getOrCreate_sameUrlTwice_returnsSameRecord() {
        TrackedUrl first = repository.getOrCreate("https://github.com/x/y");
        TrackedUrl second = repository.getOrCreate("https://github.com/x/y");

        // id не меняется — возвращается существующая запись
        assertThat(first.id()).isEqualTo(second.id());
    }

    @Test
    void findByUrl_existingUrl_returnsRecord() {
        repository.getOrCreate("https://github.com/x/y");

        assertThat(repository.findByUrl("https://github.com/x/y")).isPresent();
    }

    @Test
    void findByUrl_unknownUrl_returnsEmpty() {
        assertThat(repository.findByUrl("https://github.com/x/y")).isEmpty();
    }

    @Test
    void updateLastUpdated_setsDate() {
        repository.getOrCreate("https://github.com/x/y");
        OffsetDateTime date = OffsetDateTime.parse("2026-01-15T10:00:00+00:00");

        repository.updateLastUpdated("https://github.com/x/y", date);

        assertThat(repository.findByUrl("https://github.com/x/y"))
                .isPresent()
                .get()
                .extracting(TrackedUrl::lastUpdatedAt)
                .isEqualTo(date);
    }

    @Test
    void updateLastUpdated_nonExistentUrl_doesNothing() {
        // Обновление несуществующего URL не должно выбрасывать исключение
        repository.updateLastUpdated("https://github.com/x/y", OffsetDateTime.parse("2026-01-15T10:00:00+00:00"));

        assertThat(repository.findByUrl("https://github.com/x/y")).isEmpty();
    }
}
