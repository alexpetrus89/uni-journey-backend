
package com.alex.unijourneybackend.modules.notification.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.lang.NonNull;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;

public interface NotificationDeliveryRepositoryPort {

    /**
     * Saves the given notification delivery.
     *
     * @param delivery the notification delivery to save
     * @return the saved notification delivery
     */
    @NonNull
    NotificationDelivery save(@NonNull NotificationDelivery delivery);

    /**
     * Finds a notification delivery by its ID.
     *
     * @param id the ID of the notification delivery to find
     * @return an Optional containing the notification delivery if found, or empty if not found
     */
    @NonNull
    Optional<NotificationDelivery> findById(@NonNull UUID id);

    /**
     * Finds a notification delivery by its event ID, recipient key, and channel.
     *
     * @param eventId the ID of the event
     * @param recipientKey the key of the recipient
     * @param channel the channel of the notification
     * @return an Optional containing the notification delivery if found, or empty if not found
     */
    @NonNull
    Optional<NotificationDelivery> findByEventIdAndRecipientKeyAndChannel(
        @NonNull UUID eventId,
        @NonNull String recipientKey,
        @NonNull NotificationChannel channel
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
        @NonNull UUID eventId,
        @NonNull String recipientKey,
        @NonNull NotificationChannel channel
    );

    /**
     * Finds all pending notification deliveries before the given instant.
     *
     * @param now the instant to compare against
     * @return a list of pending notification deliveries
     */
    @NonNull
    List<NotificationDelivery> findPendingBefore(@NonNull Instant now);


    /**
     * Finds and locks pending deliveries eligible for processing.
     * Must be invoked within an active transaction.
     */
    @NonNull
    List<NotificationDelivery> findPendingForUpdate(@NonNull Instant now, int batchSize);


    /**
     * Finds and locks a notification delivery by its ID.
     * Must be invoked within an active transaction.
     *
     * @param id the ID of the notification delivery
     * @return an Optional containing the locked delivery if found
     */
    @NonNull
    Optional<NotificationDelivery> findByIdForUpdate(@NonNull UUID id);


    /**
     * Saves the given notification delivery if it does not already exist.
     *
     * @param delivery the notification delivery to save
     * @return an Optional containing the saved notification delivery if it was saved, or empty if it already existed
     */
    @NonNull
    Optional<NotificationDelivery> saveIfNew(@NonNull NotificationDelivery delivery);


}

