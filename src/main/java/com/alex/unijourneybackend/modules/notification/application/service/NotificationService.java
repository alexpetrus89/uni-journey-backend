package com.alex.unijourneybackend.modules.notification.application.service;

/**
 * Notification maintenance (scheduled jobs). Operations exposed over REST go through the
 * CommandBus/QueryBus: {@code GetActiveNotificationsQuery}, {@code MarkNotificationAsReadCommand}.
 */
public interface NotificationService {

    /**
     * Clean expired notifications.
     * @return the number of deleted notifications
     */
    int cleanExpiredNotifications();


}
