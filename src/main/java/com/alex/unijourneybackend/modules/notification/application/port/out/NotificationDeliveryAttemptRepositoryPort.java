
package com.alex.unijourneybackend.modules.notification.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;


import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDeliveryAttempt;

public interface NotificationDeliveryAttemptRepositoryPort {

    /**
     * Saves the given notification delivery attempt.
     *
     * @param attempt the notification delivery attempt to save
     * @return the saved notification delivery attempt
     */
    NotificationDeliveryAttempt save(NotificationDeliveryAttempt attempt);

    /**
     * Finds a notification delivery attempt by its ID.
     *
     * @param id the ID of the notification delivery attempt to find
     * @return an Optional containing the notification delivery attempt if found, or empty if not found
     */
    Optional<NotificationDeliveryAttempt> findById(UUID id);

    /**
     * Finds all notification delivery attempts for a given delivery ID, ordered by attempt number.
     *
     * @param deliveryId the ID of the notification delivery
     * @return a list of notification delivery attempts
     */
    List<NotificationDeliveryAttempt> findByDeliveryIdOrderByAttemptNumber(UUID deliveryId);

    /**
     * Gets the next attempt number for a given notification delivery.
     *
     * @param deliveryId the ID of the notification delivery
     * @return the next attempt number
     */
    int getNextAttemptNumber(UUID deliveryId);


}

