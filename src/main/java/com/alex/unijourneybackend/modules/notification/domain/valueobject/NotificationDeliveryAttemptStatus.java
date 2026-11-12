
package com.alex.unijourneybackend.modules.notification.domain.valueobject;

public enum NotificationDeliveryAttemptStatus {

    IN_PROGRESS,
    SUCCEEDED,
    FAILED,
    TIMED_OUT;

    public boolean isCompleted() {
        return this != IN_PROGRESS;
    }

    public boolean isSuccessful() {
        return this == SUCCEEDED;
    }


}
