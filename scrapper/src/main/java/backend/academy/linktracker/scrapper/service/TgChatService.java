package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.exception.ChatAlreadyExistsException;
import backend.academy.linktracker.scrapper.exception.ChatNotFoundException;
import backend.academy.linktracker.scrapper.repository.SubscriptionRepository;
import backend.academy.linktracker.scrapper.repository.TgChatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Бизнес-логика управления Telegram-чатами */
@Service
@Slf4j
@RequiredArgsConstructor
public class TgChatService {

    private final TgChatRepository chatRepository;
    private final SubscriptionRepository subscriptionRepository;

    /**
     * Регистрирует новый чат
     *
     * @param chatId идентификатор чата
     * @throws ChatAlreadyExistsException если чат уже зарегистрирован
     */
    @Transactional
    public void register(long chatId) {
        if (chatRepository.exists(chatId)) {
            throw new ChatAlreadyExistsException(chatId);
        }
        chatRepository.save(chatId);
        log.atInfo().addKeyValue("chatId", chatId).log("Chat registered");
    }

    /**
     * Удаляет зарегистрированный чат вместе со всеми его подписками.
     * URL, на которые больше нет подписчиков, также удаляются
     *
     * @param chatId идентификатор чата
     * @throws ChatNotFoundException если чат не найден
     */
    @Transactional
    public void delete(long chatId) {
        if (!chatRepository.exists(chatId)) {
            throw new ChatNotFoundException(chatId);
        }
        subscriptionRepository.deleteAllByChatId(chatId);
        chatRepository.delete(chatId);
        log.atInfo().addKeyValue("chatId", chatId).log("Chat deleted with all subscriptions");
    }
}
