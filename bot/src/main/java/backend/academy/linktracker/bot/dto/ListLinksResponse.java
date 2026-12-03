package backend.academy.linktracker.bot.dto;

import java.util.List;
import lombok.Builder;

@Builder
public record ListLinksResponse(List<LinkResponse> links, Integer size) {}
