package backend.academy.linktracker.bot.properties;

import jakarta.validation.constraints.NotNull;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.validator.constraints.URL;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app")
@Validated
@Getter
@Setter
@EqualsAndHashCode
@NoArgsConstructor
public class ApplicationProperties {

    @NotNull
    private Scrapper scrapper;

    @Getter
    @Setter
    public static class Scrapper {
        @NotNull
        @URL
        private String baseUrl;
    }
}
