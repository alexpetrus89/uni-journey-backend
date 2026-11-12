
package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.time.Instant;
import java.util.UUID;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDeliveryAttempt;
import com.alex.unijourneybackend.modules.notification.domain.valueobject.NotificationDeliveryAttemptStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(
    schema = "communication",
    name = "notification_delivery_attempt"
)
public class NotificationDeliveryAttemptJpaEntity {

    @Id
    private UUID id;

    @Column(name = "delivery_id", nullable = false)
    private UUID deliveryId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private NotificationDeliveryAttemptStatus status;

    @Column(name = "transport_reference")
    private String transportReference;

    @Column(name = "error_code", length = 100)
    private String errorCode;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    protected NotificationDeliveryAttemptJpaEntity() {}

    public UUID getId() { return id; }

    public UUID getDeliveryId() { return deliveryId; }

    public int getAttemptNumber() { return attemptNumber; }

    public Instant getStartedAt() { return startedAt; }

    public Instant getCompletedAt() { return completedAt; }

    public NotificationDeliveryAttemptStatus getStatus() { return status; }

    public String getTransportReference() { return transportReference; }

    public String getErrorCode() { return errorCode; }

    public String getErrorMessage() { return errorMessage; }

    public void updateFromDomain(NotificationDeliveryAttempt attempt) {
        this.id = attempt.getId();
        this.deliveryId = attempt.getDeliveryId();
        this.attemptNumber = attempt.getAttemptNumber();
        this.startedAt = attempt.getStartedAt();
        this.completedAt = attempt.getCompletedAt();
        this.status = attempt.getStatus();
        this.transportReference = attempt.getTransportReference();
        this.errorCode = attempt.getErrorCode();
        this.errorMessage = attempt.getErrorMessage();
    }


}
