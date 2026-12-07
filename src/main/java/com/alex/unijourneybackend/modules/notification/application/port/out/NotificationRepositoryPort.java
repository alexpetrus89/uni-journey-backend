package com.alex.unijourneybackend.modules.notification.application.port.out;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;


public interface NotificationRepositoryPort {

    /**
     * Finds a notification by its ID.
     * @param id the notification ID
     * @return Optional<Notification>
     */
    Optional<Notification> findById(Long id);


    /**
     * Finds all unread and active notifications for a user.
     * @param userId the user ID
     * @param now the current datetime used as expiry threshold
     * @param page page of results, newest first
     * @return one page of active notifications
     */
    PageResult<Notification> findUnreadActiveByUserId(UserId userId, LocalDateTime now, PageQuery page);


    /**
     * Save notification.
     * @param notification
     * @return Notification
     */
    /** Every notification of a user, newest first (personal data export). */
    List<Notification> findAllByUserId(UserId userId);

    Notification save(Notification notification);


    /**
     * Save notification if it is new.
     * @param notification
     * @return Optional<Notification>
     */
    Optional<Notification> saveIfNew(Notification notification);


    /**
     * Deletes all notifications expired before the given datetime.
     * @param now the expiry threshold
     * @return the number of deleted notifications
     */
    int deleteExpiredBefore(LocalDateTime now);


}
