package backend.academy.linktracker.scrapper.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "app.access-type=ORM")
public class OrmScrapperApiIntegrationTest extends AbstractApiIntegrationTest {}
