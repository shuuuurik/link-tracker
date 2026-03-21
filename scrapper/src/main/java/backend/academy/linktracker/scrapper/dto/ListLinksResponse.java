package backend.academy.linktracker.scrapper.dto;

import java.util.List;
import lombok.Builder;

@Builder
public record ListLinksResponse(List<LinkResponse> links, Integer size) {}
