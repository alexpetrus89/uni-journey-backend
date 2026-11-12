
package com.alex.unijourneybackend.modules.notification.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.modules.notification.domain.valueobject.NotificationDeliveryAttemptStatus;

public final class NotificationDeliveryAttempt {

    private final UUID id;
    private final UUID deliveryId;
    private final int attemptNumber;

    private final Instant startedAt;
    private Instant completedAt;

    private NotificationDeliveryAttemptStatus status;

    private String transportReference;
    private String errorCode;
    private String errorMessage;

    private NotificationDeliveryAttempt(
        UUID id,
        UUID deliveryId,
        int attemptNumber,
        Instant startedAt,
        Instant completedAt,
        NotificationDeliveryAttemptStatus status,
        String transportReference,
        String errorCode,
        String errorMessage
    ) {
        this.id = Objects.requireNonNull(id, "Attempt id is required");
        this.deliveryId = Objects.requireNonNull(deliveryId, "Delivery id is required");

        if (attemptNumber <= 0)
            throw new IllegalArgumentException("Attempt number must be greater than zero");

        this.attemptNumber = attemptNumber;
        this.startedAt = Objects.requireNonNull(startedAt, "Started at is required");
        this.completedAt = completedAt;

        this.status = Objects.requireNonNull(status, "Status is required");

        this.transportReference = transportReference;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;

        validate();
    }

    public static NotificationDeliveryAttempt start(
        UUID id,
        UUID deliveryId,
        int attemptNumber,
        Instant startedAt
    ) {
        return new NotificationDeliveryAttempt(
            id,
            deliveryId,
            attemptNumber,
            startedAt,
            null,
            NotificationDeliveryAttemptStatus.IN_PROGRESS,
            null,
            null,
            null
        );
    }

    public static NotificationDeliveryAttempt restore(
        UUID id,
        UUID deliveryId,
        int attemptNumber,
        Instant startedAt,
        Instant completedAt,
        NotificationDeliveryAttemptStatus status,
        String transportReference,
        String errorCode,
        String errorMessage
    ) {
        return new NotificationDeliveryAttempt(
            id,
            deliveryId,
            attemptNumber,
            startedAt,
            completedAt,
            status,
            transportReference,
            errorCode,
            errorMessage
        );
    }

    public void completeSuccessfully(Instant completedAt, String transportReference) {
        requireInProgress();

        this.completedAt = Objects.requireNonNull(completedAt);
        this.transportReference = transportReference;
        this.status = NotificationDeliveryAttemptStatus.SUCCEEDED;
    }

    public void markFailed(Instant completedAt, String errorCode, String errorMessage) {
        requireInProgress();

        this.completedAt = Objects.requireNonNull(completedAt);
        this.errorCode = errorCode;
        this.errorMessage = requireText(errorMessage, "Error message is required");
        this.status = NotificationDeliveryAttemptStatus.FAILED;
    }

    public void markTimedOut(Instant completedAt, String errorMessage) {
        requireInProgress();

        this.completedAt = Objects.requireNonNull(completedAt);
        this.errorMessage = requireText(errorMessage, "Timeout description is required");
        this.status = NotificationDeliveryAttemptStatus.TIMED_OUT;
    }

    private void requireInProgress() {
        if (status != NotificationDeliveryAttemptStatus.IN_PROGRESS)
            throw new IllegalStateException("Attempt is already completed: " + status);
    }

    private void validate() {
        if (status == NotificationDeliveryAttemptStatus.IN_PROGRESS && completedAt != null)
            throw new IllegalArgumentException("An in-progress attempt cannot have completedAt");

        if (status != NotificationDeliveryAttemptStatus.IN_PROGRESS && completedAt == null)
            throw new IllegalArgumentException("A completed attempt must have completedAt");

        if (status == NotificationDeliveryAttemptStatus.FAILED
                && (errorMessage == null || errorMessage.isBlank()))
            throw new IllegalArgumentException("A failed attempt must have an error message");

        if (status == NotificationDeliveryAttemptStatus.TIMED_OUT
                && (errorMessage == null || errorMessage.isBlank()))
            throw new IllegalArgumentException("A timed-out attempt must have an error message");
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(message);
        return value;
    }

    public UUID getId() { return id; }
    public UUID getDeliveryId() { return deliveryId; }
    public int getAttemptNumber() { return attemptNumber; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public NotificationDeliveryAttemptStatus getStatus() { return status; }
    public String getTransportReference() { return transportReference; }
    public String getErrorCode() { return errorCode; }
    public String getErrorMessage() { return errorMessage; }


}
