package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;

/** Стратегия отправки уведомлений из Scrapper в Bot. */
public interface NotificationSender {

    /**
     * Отправляет уведомление об обновлении ссылки всем подписанным чатам.
     *
     * @param update данные об обновлении
     */
    void sendUpdate(LinkUpdate update);
}
