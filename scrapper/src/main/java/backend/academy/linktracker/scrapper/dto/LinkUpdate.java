package backend.academy.linktracker.scrapper.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Builder;
import org.hibernate.validator.constraints.URL;

@Builder
public record LinkUpdate(
        Long id,

        @NotNull @URL String url,

        String description,

        @NotNull List<Long> tgChatIds) {}
