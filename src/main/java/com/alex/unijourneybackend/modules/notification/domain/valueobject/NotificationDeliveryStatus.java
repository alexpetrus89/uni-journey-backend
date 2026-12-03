package com.alex.unijourneybackend.modules.notification.domain.valueobject;

/**
 * State of one delivery (one channel, one recipient).
 * <ul>
 *   <li>PENDING: waiting for the worker (first attempt or a retry);</li>
 *   <li>PROCESSING: claimed by the worker, attempt in progress;</li>
 *   <li>ACCEPTED: handed to the transport (SMTP server, STOMP broker);</li>
 *   <li>SKIPPED: WebSocket only, the recipient had no open session: the notification is still
 *       in their list and shows up at the next sign-in;</li>
 *   <li>FAILED: every attempt failed.</li>
 * </ul>
 */
public enum NotificationDeliveryStatus {

    PENDING,
    PROCESSING,
    ACCEPTED,
    SKIPPED,
    FAILED;

    public boolean isTerminal() {
        return this == ACCEPTED || this == SKIPPED || this == FAILED;
    }

    public boolean isSuccessful() {
        return this == ACCEPTED;
    }

    public boolean canBeProcessed() {
        return this == PENDING;
    }
}
