package backend.academy.linktracker.scrapper.exception;

import backend.academy.linktracker.scrapper.dto.ApiErrorResponse;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ChatNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiErrorResponse handleChatNotFound(ChatNotFoundException ex) {
        return ApiErrorResponse.builder()
                .description("Чат не найден")
                .code("404")
                .exceptionName(ex.getClass().getSimpleName())
                .stacktrace(buildStackTrace(ex))
                .build();
    }

    @ExceptionHandler(ChatAlreadyExistsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiErrorResponse handleChatAlreadyExists(ChatAlreadyExistsException ex) {
        return ApiErrorResponse.builder()
                .description("Чат уже существует")
                .code("409")
                .exceptionName(ex.getClass().getSimpleName())
                .stacktrace(buildStackTrace(ex))
                .build();
    }

    @ExceptionHandler(LinkNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiErrorResponse handleLinkNotFound(LinkNotFoundException ex) {
        return ApiErrorResponse.builder()
                .description("Ссылка не найдена")
                .code("404")
                .exceptionName(ex.getClass().getSimpleName())
                .stacktrace(buildStackTrace(ex))
                .build();
    }

    @ExceptionHandler(LinkAlreadyTrackedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiErrorResponse handleLinkAlreadyTracked(LinkAlreadyTrackedException ex) {
        return ApiErrorResponse.builder()
                .description("Ссылка уже отслеживается")
                .code("409")
                .exceptionName(ex.getClass().getSimpleName())
                .stacktrace(buildStackTrace(ex))
                .build();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse handleValidation(MethodArgumentNotValidException ex) {
        return ApiErrorResponse.builder()
                .description("Некорректные параметры запроса")
                .code("400")
                .exceptionName(ex.getClass().getSimpleName())
                .stacktrace(buildStackTrace(ex))
                .build();
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiErrorResponse handleUnexpected(Exception ex) {
        return ApiErrorResponse.builder()
                .description("Внутренняя ошибка сервера")
                .code("500")
                .exceptionName(ex.getClass().getSimpleName())
                .stacktrace(buildStackTrace(ex))
                .build();
    }

    /** Вспомогательный метод для получения списка {@link StackTraceElement} из {@link Exception} в виде списка строк */
    private List<String> buildStackTrace(Exception ex) {
        return Arrays.stream(ex.getStackTrace())
                .map(StackTraceElement::toString)
                .toList();
    }
}
