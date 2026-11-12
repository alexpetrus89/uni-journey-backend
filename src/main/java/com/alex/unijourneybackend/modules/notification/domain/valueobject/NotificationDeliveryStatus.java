
package com.alex.unijourneybackend.modules.notification.domain.valueobject;

public enum NotificationDeliveryStatus {

    PENDING,
    PROCESSING,
    AWAITING_ACK,
    ACCEPTED,
    RECEIVED,
    FAILED;

    public boolean isTerminal() {
        return this == ACCEPTED || this == RECEIVED || this == FAILED;
    }

    public boolean isSuccessful() {
        return this == ACCEPTED || this == RECEIVED;
    }

    public boolean canBeProcessed() {
        return this == PENDING;
    }


}
