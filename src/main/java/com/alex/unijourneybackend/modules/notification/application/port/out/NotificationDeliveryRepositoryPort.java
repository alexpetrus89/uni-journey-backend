
package com.alex.unijourneybackend.modules.notification.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;


import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;

public interface NotificationDeliveryRepositoryPort {

    /**
     * Saves the given notification delivery.
     *
     * @param delivery the notification delivery to save
     * @return the saved notification delivery
     */
    NotificationDelivery save(NotificationDelivery delivery);

    /**
     * Finds a notification delivery by its ID.
     *
     * @param id the ID of the notification delivery to find
     * @return an Optional containing the notification delivery if found, or empty if not found
     */
    Optional<NotificationDelivery> findById(UUID id);

    /**
     * Finds a notification delivery by its event ID, recipient key, and channel.
     *
     * @param eventId the ID of the event
     * @param recipientKey the key of the recipient
     * @param channel the channel of the notification
     * @return an Optional containing the notification delivery if found, or empty if not found
     */
    Optional<NotificationDelivery> findByEventIdAndRecipientKeyAndChannel(
        UUID eventId,
        String recipientKey,
        NotificationChannel channel
    );

    /**
     * Checks if a notification delivery exists with the given event ID, recipient key, and channel.
     *
     * @param eventId the ID of the event
     * @param recipientKey the key of the recipient
     * @param channel the channel of the notification
     * @return true if a notification delivery exists with the given criteria, false otherwise
     */
    boolean existsByEventIdAndRecipientKeyAndChannel(
        UUID eventId,
        String recipientKey,
        NotificationChannel channel
    );

    /**
     * Finds all pending notification deliveries before the given instant.
     *
     * @param now the instant to compare against
     * @return a list of pending notification deliveries
     */
    List<NotificationDelivery> findPendingBefore(Instant now);


    /**
     * Finds and locks pending deliveries eligible for processing.
     * Must be invoked within an active transaction.
     */
    List<NotificationDelivery> findPendingForUpdate(Instant now, int batchSize);


    /**
     * Finds and locks a notification delivery by its ID.
     * Must be invoked within an active transaction.
     *
     * @param id the ID of the notification delivery
     * @return an Optional containing the locked delivery if found
     */
    Optional<NotificationDelivery> findByIdForUpdate(UUID id);


    /**
     * Saves the given notification delivery if it does not already exist.
     *
     * @param delivery the notification delivery to save
     * @return an Optional containing the saved notification delivery if it was saved, or empty if it already existed
     */
    Optional<NotificationDelivery> saveIfNew(NotificationDelivery delivery);


}

