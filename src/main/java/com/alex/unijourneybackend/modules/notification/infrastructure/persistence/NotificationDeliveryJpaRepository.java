
package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;

import jakarta.persistence.LockModeType;

public interface NotificationDeliveryJpaRepository
    extends JpaRepository<NotificationDeliveryJpaEntity, UUID>,
        NotificationDeliveryJpaRepositoryCustom {

    Optional<NotificationDeliveryJpaEntity> findByEventIdAndRecipientKeyAndChannel(
        UUID eventId,
        String recipientKey,
        NotificationChannel channel
    );

    boolean existsByEventIdAndRecipientKeyAndChannel(
        UUID eventId,
        String recipientKey,
        NotificationChannel channel
    );


    @Modifying
    @Query(value = """
        INSERT INTO communication.notification_delivery (
            id,
            notification_id,
            event_id,
            channel,
            recipient_user_id,
            recipient_email,
            recipient_key,
            subject,
            message,
            status,
            created_at,
            next_attempt_at,
            last_attempt_at,
            accepted_at,
            received_at,
            last_error,
            version
        )
        VALUES (
            :id,
            :notificationId,
            :eventId,
            :channel,
            :recipientUserId,
            :recipientEmail,
            :recipientKey,
            :subject,
            :message,
            :status,
            :createdAt,
            :nextAttemptAt,
            :lastAttemptAt,
            :acceptedAt,
            :receivedAt,
            :lastError,
            0
        )
        ON CONFLICT (
            event_id,
            recipient_key,
            channel
        ) DO NOTHING
        """, nativeQuery = true)
    int insertIfAbsent(
        @Param("id") UUID id,
        @Param("notificationId") Long notificationId,
        @Param("eventId") UUID eventId,
        @Param("channel") String channel,
        @Param("recipientUserId") UUID recipientUserId,
        @Param("recipientEmail") String recipientEmail,
        @Param("recipientKey") String recipientKey,
        @Param("subject") String subject,
        @Param("message") String message,
        @Param("status") String status,
        @Param("createdAt") Instant createdAt,
        @Param("nextAttemptAt") Instant nextAttemptAt,
        @Param("lastAttemptAt") Instant lastAttemptAt,
        @Param("acceptedAt") Instant acceptedAt,
        @Param("receivedAt") Instant receivedAt,
        @Param("lastError") String lastError
    );


    /**
     * Finds all pending notification deliveries before the given instant.
     *
     * @param now the instant to compare against
     * @return a list of pending notification deliveries
     */
    @Query("""
        SELECT d
        FROM NotificationDeliveryJpaEntity d
        WHERE d.status = com.alex.unijourneybackend.modules.notification.domain.valueobject.NotificationDeliveryStatus.PENDING
            AND d.nextAttemptAt <= :now
        ORDER BY d.nextAttemptAt ASC, d.id ASC
    """)
    List<NotificationDeliveryJpaEntity> findPendingBefore(@Param("now") Instant now);



    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT d
        FROM NotificationDeliveryJpaEntity d
        WHERE d.id = :id
    """)
    Optional<NotificationDeliveryJpaEntity> findByIdForUpdate(@Param("id") UUID id);


}
