package backend.academy.linktracker.scrapper.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import org.hibernate.validator.constraints.URL;

@Builder
public record RemoveLinkRequest(@NotNull @URL String link) {}
