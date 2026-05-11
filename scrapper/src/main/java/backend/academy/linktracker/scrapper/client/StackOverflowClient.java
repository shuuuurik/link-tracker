package backend.academy.linktracker.scrapper.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Декларативный HTTP-клиент для Stack Exchange API v2.3 */
@HttpExchange
public interface StackOverflowClient {

    /**
     * Получает информацию о вопросах по их идентификаторам.
     *
     * @param ids идентификаторы вопросов через {@code ;} (например, {@code "12345;67890"})
     * @return обёртка {@link StackOverflowResponse} со списком вопросов
     */
    @GetExchange("/questions/{ids}")
    StackOverflowResponse getQuestion(
            @PathVariable String ids,
            @RequestParam String site,
            @RequestParam String key,
            @RequestParam("access_token") String accessToken);

    /**
     * Возвращает список ответов на вопрос, созданных или обновлённых после указанной даты.
     * <a href="https://api.stackexchange.com/docs/answers-on-questions">api.stackexchange.com/docs</a>
     *
     * @param ids ids идентификаторы вопросов через {@code ;} (например, {@code "12345;67890"})
     * @param site site название сайта Stack Exchange (например, {@code "stackoverflow"})
     * @param key ключ приложения для доступа к API
     * @param accessToken accessToken токен доступа для аутентификации
     * @param order порядок сортировки: {@code asc} (по возрастанию) или {@code desc} (по убыванию)
     * @param sort поле для сортировки результатов: {@code activity}, {@code creation} или {@code votes}
     * @param fromdate Unix timestamp (в секундах), фильтрует ответы, созданные после указанной даты
     * @return объект {@link StackOverflowAnswerResponse} со списком ответов на вопрос
     */
    @GetExchange("/questions/{ids}/answers")
    StackOverflowAnswerResponse getAnswers(
            @PathVariable String ids,
            @RequestParam String site,
            @RequestParam String key,
            @RequestParam("access_token") String accessToken,
            @RequestParam String order,
            @RequestParam String sort,
            @RequestParam long fromdate);

    /**
     * Возвращает список комментариев к вопросу, созданных после указанной даты.
     * <a href="https://api.stackexchange.com/docs/comments-on-questions">api.stackexchange.com/docs</a>
     *
     * @param ids идентификаторы вопросов через {@code ;} (например, {@code "12345;67890"})
     * @param site название сайта Stack Exchange (например, {@code "stackoverflow"})
     * @param key ключ приложения для доступа к API
     * @param accessToken токен доступа для аутентификации
     * @param order порядок сортировки: {@code asc} (по возрастанию) или {@code desc} (по убыванию)
     * @param sort поле для сортировки результатов: {@code creation} или {@code votes}
     * @param fromdate Unix timestamp (в секундах), фильтрует комментарии, созданные после указанной даты
     * @return объект {@link StackOverflowCommentResponse} со списком комментариев к вопросу
     */
    @GetExchange("/questions/{ids}/comments")
    StackOverflowCommentResponse getComments(
            @PathVariable String ids,
            @RequestParam String site,
            @RequestParam String key,
            @RequestParam("access_token") String accessToken,
            @RequestParam String order,
            @RequestParam String sort,
            @RequestParam long fromdate);
}
