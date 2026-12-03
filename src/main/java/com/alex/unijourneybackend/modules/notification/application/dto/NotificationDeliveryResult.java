package com.alex.unijourneybackend.modules.notification.application.dto;

/** Outcome of one delivery attempt, as reported by the worker. */
public record NotificationDeliveryResult(
    Outcome outcome,
    String transportReference,
    String errorCode,
    String errorMessage
) {

    public enum Outcome {
        /** The transport took the message. */
        SENT,
        /** Nothing was sent on purpose (WebSocket recipient offline): no retry. */
        SKIPPED,
        /** The transport failed: retry, then FAILED. */
        FAILED
    }

    public static NotificationDeliveryResult success(String transportReference) {
        return new NotificationDeliveryResult(Outcome.SENT, transportReference, null, null);
    }

    public static NotificationDeliveryResult skipped(String reason) {
        return new NotificationDeliveryResult(Outcome.SKIPPED, null, null, reason);
    }

    public static NotificationDeliveryResult failure(String errorCode, String errorMessage) {
        return new NotificationDeliveryResult(Outcome.FAILED, null, errorCode, errorMessage);
    }

    public NotificationDeliveryResult {
        if (outcome == null)
            throw new IllegalArgumentException("An outcome is required");
        if (outcome == Outcome.SENT && (errorCode != null || errorMessage != null))
            throw new IllegalArgumentException("A successful result cannot contain error information");
        if (outcome != Outcome.SENT && (errorMessage == null || errorMessage.isBlank()))
            throw new IllegalArgumentException("A skipped or failed result requires a reason");
    }

    public boolean successful() {
        return outcome == Outcome.SENT;
    }
}
