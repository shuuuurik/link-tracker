package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.client.GitHubIssueResponse;
import backend.academy.linktracker.scrapper.client.StackOverflowAnswerResponse;
import backend.academy.linktracker.scrapper.client.StackOverflowCommentResponse;
import org.springframework.stereotype.Service;

/** Формирует текстовые описания для уведомлений об обновлениях. */
@Service
public class UpdateMessageFormatter {

    private static final int PREVIEW_LENGTH = 200;

    /**
     * Форматирует сообщение о новом GitHub Issue или Pull Request.
     *
     * @param issue данные Issue/PR из GitHub API
     * @return отформатированная строка для отправки пользователю
     */
    public String formatGitHubIssue(GitHubIssueResponse issue) {
        String type = issue.isPullRequest() ? "Pull Request" : "Issue";
        String preview = truncate(issue.body());
        String author = issue.user() != null ? issue.user().login() : "unknown";

        return String.format("""
            Новый %s на GitHub
            %s
            Автор: %s
            Создан: %s
            Превью: %s
            """, type, issue.title(), author, issue.createdAt(), preview);
    }

    /**
     * Форматирует сообщение о новом ответе на вопрос StackOverflow.
     *
     * @param questionTitle заголовок вопроса (запрашивается отдельно через /questions/{ids})
     * @param answer        данные ответа из Stack Exchange API
     * @return отформатированная строка для отправки пользователю
     */
    public String formatStackOverflowAnswer(String questionTitle, StackOverflowAnswerResponse.AnswerItem answer) {
        String author = answer.owner() != null ? answer.owner().displayName() : "unknown";
        String preview = truncate(answer.bodyMarkdown());

        return String.format("""
                Новый ответ на StackOverflow
                Вопрос: %s
                Автор: %s
                Создан: %s
                Превью: %s
                """, questionTitle, author, answer.creationDate(), preview);
    }

    /**
     * Форматирует сообщение о новом комментарии к вопросу StackOverflow.
     *
     * @param questionTitle заголовок вопроса
     * @param comment       данные комментария из Stack Exchange API
     * @return отформатированная строка для отправки пользователю
     */
    public String formatStackOverflowComment(String questionTitle, StackOverflowCommentResponse.CommentItem comment) {
        String author = comment.owner() != null ? comment.owner().displayName() : "unknown";
        String preview = truncate(comment.bodyMarkdown());

        return String.format("""
                Новый комментарий на StackOverflow
                Вопрос: %s
                Автор: %s
                Создан: %s
                Превью: %s
                """, questionTitle, author, comment.creationDate(), preview);
    }

    /**
     * Обрезает текст до {@code PREVIEW_LENGTH} символов и добавляет многоточие.
     * Если {@code text} равен {@code null} или пуст — возвращает заглушку.
     *
     * @param text исходный текст (может быть {@code null})
     * @return текст длиной не более {@code PREVIEW_LENGTH} символов
     */
    public String truncate(String text) {
        if (text == null || text.isBlank()) return "(нет описания)";
        return text.length() <= PREVIEW_LENGTH ? text : text.substring(0, PREVIEW_LENGTH) + "...";
    }
}
