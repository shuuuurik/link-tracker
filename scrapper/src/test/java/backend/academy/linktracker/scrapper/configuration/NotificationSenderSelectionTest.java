package backend.academy.linktracker.scrapper.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.scrapper.AbstractIntegrationTest;
import backend.academy.linktracker.scrapper.service.HttpNotificationSender;
import backend.academy.linktracker.scrapper.service.KafkaNotificationSender;
import backend.academy.linktracker.scrapper.service.NotificationSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/**
 * Проверяет что в зависимости от {@code app.notification-transport}
 * Spring регистрирует именно ту реализацию NotificationSender, которая нужна.
 */
public class NotificationSenderSelectionTest {

    @TestPropertySource(properties = "app.notification-transport=KAFKA")
    static class KafkaTransportTest extends AbstractIntegrationTest {

        @Autowired
        NotificationSender notificationSender;

        @Test
        void whenKafkaTransport_thenKafkaNotificationSenderIsUsed() {
            assertThat(notificationSender).isInstanceOf(KafkaNotificationSender.class);
        }
    }

    @TestPropertySource(properties = "app.notification-transport=HTTP")
    static class HttpTransportTest extends AbstractIntegrationTest {

        @Autowired
        NotificationSender notificationSender;

        @Test
        void whenHttpTransport_thenHttpNotificationSenderIsUsed() {
            assertThat(notificationSender).isInstanceOf(HttpNotificationSender.class);
        }
    }
}
