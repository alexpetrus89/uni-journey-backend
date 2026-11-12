package com.alex.unijourneybackend.modules.notification.application.dto;

public record NotificationDeliveryResult(
    boolean successful,
    String transportReference,
    String errorCode,
    String errorMessage
) {

    public static NotificationDeliveryResult success(String transportReference) {
        return new NotificationDeliveryResult(
            true,
            transportReference,
            null,
            null
        );
    }

    public static NotificationDeliveryResult failure(String errorCode, String errorMessage) {
        return new NotificationDeliveryResult(
            false,
            null,
            errorCode,
            errorMessage
        );
    }

    public NotificationDeliveryResult {
        if (successful && (errorCode != null || errorMessage != null))
            throw new IllegalArgumentException("A successful result cannot contain error information");

        if (!successful && (errorMessage == null || errorMessage.isBlank()))
            throw new IllegalArgumentException("A failed result requires an error message");
    }


}