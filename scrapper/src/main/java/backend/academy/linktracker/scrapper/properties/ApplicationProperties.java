package backend.academy.linktracker.scrapper.properties;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.validator.constraints.URL;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app")
@Component("applicationProperties")
@Validated
@Getter
@Setter
@EqualsAndHashCode
@NoArgsConstructor
public class ApplicationProperties {

    @NotNull
    private Scheduler scheduler;

    @NotNull
    private Bot bot;

    @Getter
    @Setter
    public static class Scheduler {
        @NotNull
        private Duration interval;

        @Min(50)
        @Max(500)
        private int batchSize = 100;

        @Min(1)
        @Max(16)
        private int threadCount = 1;
    }

    @Getter
    @Setter
    public static class Bot {
        @NotNull
        @URL
        private String baseUrl;
    }

    private AccessType accessType;

    private NotificationTransport notificationTransport;
}
