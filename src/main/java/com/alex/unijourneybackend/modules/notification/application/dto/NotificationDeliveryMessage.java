package com.alex.unijourneybackend.modules.notification.application.dto;

import java.util.Objects;
import java.util.UUID;

public record NotificationDeliveryMessage(
    UUID deliveryId,
    NotificationMessageContent notification
) {
    public NotificationDeliveryMessage {
        Objects.requireNonNull(deliveryId, "Delivery id is required");
        Objects.requireNonNull(notification, "Notification is required");
    }


}