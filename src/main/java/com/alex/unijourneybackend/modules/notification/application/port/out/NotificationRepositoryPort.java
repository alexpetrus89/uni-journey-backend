package com.alex.unijourneybackend.modules.notification.application.port.out;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.lang.NonNull;

import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;


public interface NotificationRepositoryPort {

    /**
     * Finds a notification by its ID.
     * @param id the notification ID
     * @return Optional<Notification>
     */
    @NonNull
    Optional<Notification> findById(@NonNull Long id);


    /**
     * Finds all unread and active notifications for a user.
     * @param userId the user ID
     * @param now the current datetime used as expiry threshold
     * @return list of active notifications
     */
    @NonNull
    List<Notification> findUnreadActiveByUserId(@NonNull UserId userId, @NonNull LocalDateTime now);


    /**
     * Save notification.
     * @param notification
     * @return Notification
     */
    @NonNull
    Notification save(@NonNull Notification notification);


    /**
     * Save notification if it is new.
     * @param notification
     * @return Optional<Notification>
     */
    @NonNull
    Optional<Notification> saveIfNew(@NonNull Notification notification);


    /**
     * Deletes all notifications expired before the given datetime.
     * @param now the expiry threshold
     * @return the number of deleted notifications
     */
    int deleteExpiredBefore(@NonNull LocalDateTime now);


}
