package com.alex.unijourneybackend.modules.notification.application.dto;

import java.util.Objects;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDeliveryAttempt;

public record ClaimedNotificationDelivery(
    NotificationDelivery delivery,
    NotificationDeliveryAttempt attempt
) {
    public ClaimedNotificationDelivery {
        Objects.requireNonNull(delivery, "Delivery is required");
        Objects.requireNonNull(attempt, "Attempt is required");

        if (!delivery.getId().equals(attempt.getDeliveryId())) {
            throw new IllegalArgumentException("Attempt does not belong to the delivery");
        }
    }


}