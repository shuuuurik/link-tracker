package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.dto.AddLinkRequest;
import backend.academy.linktracker.scrapper.dto.LinkResponse;
import backend.academy.linktracker.scrapper.dto.ListLinksResponse;
import backend.academy.linktracker.scrapper.dto.RemoveLinkRequest;
import backend.academy.linktracker.scrapper.exception.ChatNotFoundException;
import backend.academy.linktracker.scrapper.exception.LinkAlreadyTrackedException;
import backend.academy.linktracker.scrapper.exception.LinkNotFoundException;
import backend.academy.linktracker.scrapper.model.Subscription;
import backend.academy.linktracker.scrapper.model.TrackedUrl;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TgChatRepository;
import backend.academy.linktracker.scrapper.repository.TrackedUrlRepository;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Бизнес-логика управления подписками на отслеживаемые ссылки
 * <p>
 * Координирует два репозитория:
 * {@link TrackedUrlRepository} — глобальные URL записи,
 * {@link SubscriptionRepository} — подписки чатов на эти URL.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class LinkService {

    private final SubscriptionRepository subscriptionRepository;
    private final TrackedUrlRepository trackedUrlRepository;
    private final TgChatRepository chatRepository;

    /**
     * Возвращает список всех подписок чата
     *
     * @param chatId идентификатор чата
     * @return объект с массивом ссылок и их количеством
     * @throws ChatNotFoundException если чат не зарегистрирован
     */
    public ListLinksResponse getLinks(long chatId) {
        assertChatExists(chatId);

        List<LinkResponse> links = subscriptionRepository.findAllByChatId(chatId).stream()
                .map(this::toResponse)
                .toList();
        return ListLinksResponse.builder().links(links).size(links.size()).build();
    }

    /**
     * Возвращает список всех подписок чата, отфильтрованных по переданному тегу
     *
     * @param chatId идентификатор чата
     * @param tag тег для фильтрации
     * @return объект с массивом ссылок и их количеством
     * @throws ChatNotFoundException если чат не зарегистрирован
     */
    public ListLinksResponse getLinks(long chatId, String tag) {
        assertChatExists(chatId);

        List<LinkResponse> links = subscriptionRepository.findAllByChatIdAndTag(chatId, tag).stream()
                .map(this::toResponse)
                .toList();
        return ListLinksResponse.builder().links(links).size(links.size()).build();
    }

    /**
     * Создаёт подписку чата на URL
     *
     * @param chatId  идентификатор чата
     * @param request данные новой подписки
     * @return созданная подписка
     * @throws ChatNotFoundException если чат не зарегистрирован
     * @throws LinkAlreadyTrackedException если чат уже подписан на этот URL
     */
    @Transactional
    public LinkResponse addLink(long chatId, AddLinkRequest request) {
        assertChatExists(chatId);

        if (subscriptionRepository.findByChatIdAndUrl(chatId, request.link()).isPresent()) {
            throw new LinkAlreadyTrackedException(request.link());
        }

        TrackedUrl trackedUrl = trackedUrlRepository.getOrCreate(request.link());
        Subscription saved = subscriptionRepository.save(chatId, trackedUrl, request.tags());

        log.atInfo()
                .addKeyValue("chatId", chatId)
                .addKeyValue("url", request.link())
                .log("Subscription created");

        return toResponse(saved);
    }

    /**
     * Удаляет подписку чата на URL
     * Если URL больше никем не отслеживается — удаляет и саму запись URL
     *
     * @param chatId  идентификатор чата
     * @param request ссылка для удаления
     * @return удалённая ссылка
     * @throws ChatNotFoundException если чат не зарегистрирован
     * @throws LinkNotFoundException если ссылка не найдена
     */
    @Transactional
    public LinkResponse removeLink(long chatId, RemoveLinkRequest request) {
        assertChatExists(chatId);

        Subscription removed = subscriptionRepository
                .deleteByChatIdAndUrl(chatId, request.link())
                .orElseThrow(() -> new LinkNotFoundException(request.link()));

        log.atInfo()
                .addKeyValue("chatId", chatId)
                .addKeyValue("url", request.link())
                .log("Subscription removed");

        return toResponse(removed);
    }

    /** Проверяет существование чата; выбрасывает исключение если не найден */
    private void assertChatExists(long chatId) {
        if (!chatRepository.exists(chatId)) {
            throw new ChatNotFoundException(chatId);
        }
    }

    /** Конвертирует сущность {@link Subscription} в DTO ответа {@link LinkResponse} */
    private LinkResponse toResponse(Subscription sub) {
        return LinkResponse.builder()
                .id(sub.id())
                .url(URI.create(sub.trackedUrl().url()))
                .tags(sub.tags())
                .build();
    }
}
