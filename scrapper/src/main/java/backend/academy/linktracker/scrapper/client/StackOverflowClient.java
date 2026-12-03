package backend.academy.linktracker.scrapper.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Декларативный HTTP-клиент для Stack Exchange API v2.3 */
@HttpExchange
public interface StackOverflowClient {

    /**
     * Получает информацию о вопросах по их идентификаторам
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
}
