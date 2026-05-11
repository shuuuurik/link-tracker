package backend.academy.linktracker.scrapper.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "app.access-type=SQL")
public class SqlScrapperApiIntegrationTest extends AbstractApiIntegrationTest {}
