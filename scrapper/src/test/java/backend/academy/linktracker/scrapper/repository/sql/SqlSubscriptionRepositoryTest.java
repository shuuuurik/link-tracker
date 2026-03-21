package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.AbstractSubscriptionRepositoryTest;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "app.access-type=SQL")
public class SqlSubscriptionRepositoryTest extends AbstractSubscriptionRepositoryTest {}
