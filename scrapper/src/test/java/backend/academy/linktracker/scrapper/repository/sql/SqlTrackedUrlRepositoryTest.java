package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.AbstractTrackedUrlRepositoryTest;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "app.access-type=SQL")
public class SqlTrackedUrlRepositoryTest extends AbstractTrackedUrlRepositoryTest {}
