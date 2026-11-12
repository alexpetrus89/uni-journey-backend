
package com.alex.unijourneybackend.modules.notification.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.lang.NonNull;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDeliveryAttempt;

public interface NotificationDeliveryAttemptRepositoryPort {

    /**
     * Saves the given notification delivery attempt.
     *
     * @param attempt the notification delivery attempt to save
     * @return the saved notification delivery attempt
     */
    @NonNull
    NotificationDeliveryAttempt save(@NonNull NotificationDeliveryAttempt attempt);

    /**
     * Finds a notification delivery attempt by its ID.
     *
     * @param id the ID of the notification delivery attempt to find
     * @return an Optional containing the notification delivery attempt if found, or empty if not found
     */
    @NonNull
    Optional<NotificationDeliveryAttempt> findById(@NonNull UUID id);

    /**
     * Finds all notification delivery attempts for a given delivery ID, ordered by attempt number.
     *
     * @param deliveryId the ID of the notification delivery
     * @return a list of notification delivery attempts
     */
    @NonNull
    List<NotificationDeliveryAttempt> findByDeliveryIdOrderByAttemptNumber(@NonNull UUID deliveryId);

    /**
     * Gets the next attempt number for a given notification delivery.
     *
     * @param deliveryId the ID of the notification delivery
     * @return the next attempt number
     */
    int getNextAttemptNumber(@NonNull UUID deliveryId);


}

