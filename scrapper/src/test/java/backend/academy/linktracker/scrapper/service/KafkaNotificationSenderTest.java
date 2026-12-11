package backend.academy.linktracker.scrapper.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.properties.KafkaNotificationsProperties;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.json.JsonMapper;

/** Тесты для {@link KafkaNotificationSender} */
@ExtendWith(MockitoExtension.class)
public class KafkaNotificationSenderTest {

    @Mock
    KafkaTemplate<String, String> kafkaTemplate;

    KafkaNotificationsProperties properties;
    KafkaNotificationSender sender;
    JsonMapper jsonMapper = new JsonMapper();

    private static final String TOPIC = "link-updates";
    private static final String URL = "https://github.com/user/repo";

    @BeforeEach
    void setUp() {
        properties = new KafkaNotificationsProperties();
        properties.setTopic(TOPIC);
        sender = new KafkaNotificationSender(kafkaTemplate, properties, jsonMapper);
    }

    private CompletableFuture<SendResult<String, String>> successFuture() {
        var metadata = new RecordMetadata(new TopicPartition(TOPIC, 0), 0L, 0, 0L, 0, 0);
        var result = new SendResult<>(new ProducerRecord<>(TOPIC, URL, ""), metadata);
        return CompletableFuture.completedFuture(result);
    }

    @Test
    void sendUpdate_sendsJsonWithCorrectTopicAndKey() {
        when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(successFuture());
        LinkUpdate update = LinkUpdate.builder()
                .id(1L)
                .url(URL)
                .description("New issue")
                .tgChatIds(List.of(42L, 43L))
                .build();

        sender.sendUpdate(update);

        ArgumentCaptor<String> valueCaptor = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq(TOPIC), eq(URL), valueCaptor.capture());

        String json = valueCaptor.getValue();
        assertThat(json).contains("\"url\"");
        assertThat(json).contains(URL);
        assertThat(json).contains("42");
        assertThat(json).contains("New issue");
    }

    @Test
    void sendUpdate_jsonContainsAllFields() {
        when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(successFuture());
        LinkUpdate update = LinkUpdate.builder()
                .id(99L)
                .url(URL)
                .description("Desc")
                .tgChatIds(List.of(1L))
                .build();

        sender.sendUpdate(update);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(any(), any(), captor.capture());
        // Десериализуем обратно и проверяем поля
        LinkUpdate deserialized = jsonMapper.readValue(captor.getValue(), LinkUpdate.class);
        assertThat(deserialized.id()).isEqualTo(99L);
        assertThat(deserialized.url()).isEqualTo(URL);
        assertThat(deserialized.description()).isEqualTo("Desc");
        assertThat(deserialized.tgChatIds()).containsExactly(1L);
    }

    @Test
    void sendUpdate_kafkaFailure_doesNotThrow() {
        // Если Kafka недоступна — CompletableFuture завершается с ошибкой.
        // Сендер логирует ошибку, но НЕ пробрасывает — планировщик продолжает работу.
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Kafka broker unavailable")));

        LinkUpdate update = LinkUpdate.builder().url(URL).tgChatIds(List.of(1L)).build();

        // Не должно бросить исключение
        sender.sendUpdate(update);
        verify(kafkaTemplate).send(any(), any(), any());
    }
}
