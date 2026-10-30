package com.alex.unijourneybackend.modules.notification.application.service;

import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;

import com.alex.unijourneybackend.modules.notification.domain.model.Notification;

import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;


public interface NotificationService {

    /**
     * Retrieves the active notifications for a specific student.
     * @param username the username for whom to retrieve notifications
     * @return a list of active notifications for the student
     */
    List<Notification> getActiveNotifications(String username);


    /**
     * Marks a notification as read, only if it belongs to the given user.
     * @param notificationId the ID of the notification to mark as read
     * @param username the username of the authenticated caller — enforced as owner
     * @throws NoSuchElementException if the notification does not exist or does not belong to the caller.
     */
    @Transactional
    @Retryable(retryFor = PersistenceException.class, maxAttempts = 3, backoff = @Backoff(delay = 1000))
    void markAsRead(Long notificationId, String username);


    /**
     * Clean expired notifications.
     * @return the number of deleted notifications
     */
    int cleanExpiredNotifications();


}
