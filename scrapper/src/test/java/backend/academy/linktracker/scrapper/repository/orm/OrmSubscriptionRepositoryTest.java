package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.repository.AbstractSubscriptionRepositoryTest;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "app.access-type=ORM")
public class OrmSubscriptionRepositoryTest extends AbstractSubscriptionRepositoryTest {}
