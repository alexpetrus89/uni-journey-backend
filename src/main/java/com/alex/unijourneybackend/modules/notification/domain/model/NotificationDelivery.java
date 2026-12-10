
package com.alex.unijourneybackend.modules.notification.domain.model;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.modules.notification.domain.valueobject.NotificationDeliveryStatus;

public final class NotificationDelivery {

    private final UUID id;
    private final Long notificationId;
    private final UUID eventId;

    private final NotificationChannel channel;

    private final UUID recipientUserId;
    private final String recipientEmail;
    private final String recipientKey;

    private final String subject;
    /** In-app/WebSocket text, or the plain-text body of an e-mail. */
    private final String message;
    /** HTML body of an e-mail (sent with {@link #message} as multipart/alternative); null otherwise. */
    private final String htmlBody;

    private NotificationDeliveryStatus status;

    private final Instant createdAt;
    private Instant nextAttemptAt;
    private Instant lastAttemptAt;

    private Instant acceptedAt;

    private String lastError;

    private final long version;


    private NotificationDelivery(
        UUID id,
        Long notificationId,
        UUID eventId,
        NotificationChannel channel,
        UUID recipientUserId,
        String recipientEmail,
        String recipientKey,
        String subject,
        String message,
        String htmlBody,
        NotificationDeliveryStatus status,
        Instant createdAt,
        Instant nextAttemptAt,
        Instant lastAttemptAt,
        Instant acceptedAt,
        String lastError,
        long version
    ) {
        this.id = Objects.requireNonNull(id, "Delivery id is required");
        this.notificationId = notificationId;
        this.eventId = Objects.requireNonNull(eventId, "Event id is required");
        this.channel = Objects.requireNonNull(channel, "Channel is required");

        this.recipientUserId = recipientUserId;
        this.recipientEmail = recipientEmail == null ? null : recipientEmail.trim();
        this.recipientKey = requireText(recipientKey, "Recipient key is required");

        this.subject = requireText(subject, "Subject is required");
        this.message = requireText(message, "Message is required");
        this.htmlBody = htmlBody;

        this.status = Objects.requireNonNull(status, "Status is required");

        this.createdAt = Objects.requireNonNull(createdAt, "Created at is required");
        this.nextAttemptAt = Objects.requireNonNull(nextAttemptAt, "Next attempt at is required");
        this.lastAttemptAt = lastAttemptAt;

        this.acceptedAt = acceptedAt;

        this.lastError = lastError;
        if (version < 0)
            throw new IllegalArgumentException("Version cannot be negative");
        this.version = version;
        validateRecipient();
        validateStatus();
    }

    public static NotificationDelivery createEmail(
        UUID id,
        Long notificationId,
        UUID eventId,
        UUID recipientUserId,
        String recipientEmail,
        String subject,
        String message,
        String htmlBody,
        Instant now,
        Instant nextAttemptAt
    ) {
        String email = requireText(recipientEmail, "Recipient email is required").trim();

        return new NotificationDelivery(
            id,
            notificationId,
            eventId,
            NotificationChannel.EMAIL,
            recipientUserId,
            email,
            email.toLowerCase(Locale.ROOT),
            subject,
            message,
            htmlBody,
            NotificationDeliveryStatus.PENDING,
            now,
            nextAttemptAt,
            null,
            null,
            null,
            0
        );
    }

    public static NotificationDelivery createWebSocket(
        UUID id,
        Long notificationId,
        UUID eventId,
        UUID recipientUserId,
        String subject,
        String message,
        Instant now,
        Instant nextAttemptAt
    ) {
        Objects.requireNonNull(recipientUserId, "WebSocket recipient user id is required");

        return new NotificationDelivery(
            id,
            notificationId,
            eventId,
            NotificationChannel.WEB_SOCKET,
            recipientUserId,
            null,
            recipientUserId.toString(),
            subject,
            message,
            null,
            NotificationDeliveryStatus.PENDING,
            now,
            nextAttemptAt,
            null,
            null,
            null,
            0
        );
    }

    public static NotificationDelivery restore(
        UUID id,
        Long notificationId,
        UUID eventId,
        NotificationChannel channel,
        UUID recipientUserId,
        String recipientEmail,
        String recipientKey,
        String subject,
        String message,
        String htmlBody,
        NotificationDeliveryStatus status,
        Instant createdAt,
        Instant nextAttemptAt,
        Instant lastAttemptAt,
        Instant acceptedAt,
        String lastError,
        long version
    ) {
        return new NotificationDelivery(
            id,
            notificationId,
            eventId,
            channel,
            recipientUserId,
            recipientEmail,
            recipientKey,
            subject,
            message,
            htmlBody,
            status,
            createdAt,
            nextAttemptAt,
            lastAttemptAt,
            acceptedAt,
            lastError,
            version
        );
    }

    public void startProcessing(Instant now) {
        requireStatus(NotificationDeliveryStatus.PENDING);

        status = NotificationDeliveryStatus.PROCESSING;
        lastAttemptAt = Objects.requireNonNull(now);
    }

    /** The transport took the message: the SMTP server for an e-mail, the STOMP broker for a WebSocket push. */
    public void markAccepted(Instant now) {
        requireStatus(NotificationDeliveryStatus.PROCESSING);

        acceptedAt = Objects.requireNonNull(now);
        status = NotificationDeliveryStatus.ACCEPTED;
        lastError = null;
    }

    /** WebSocket push not sent because the recipient was offline; the reason is kept in lastError. */
    public void markSkipped(String reason) {
        requireChannel(NotificationChannel.WEB_SOCKET);
        requireStatus(NotificationDeliveryStatus.PROCESSING);

        lastError = requireText(reason, "Skip reason is required");
        status = NotificationDeliveryStatus.SKIPPED;
    }

    public void scheduleRetry(Instant nextAttemptAt, String error) {
        requireStatus(NotificationDeliveryStatus.PROCESSING);

        this.nextAttemptAt = Objects.requireNonNull(nextAttemptAt);
        this.lastError = requireText(error, "Retry error is required");
        this.status = NotificationDeliveryStatus.PENDING;
    }

    public void markFailed(String error) {
        requireStatus(NotificationDeliveryStatus.PROCESSING);

        this.lastError = requireText(error, "Failure reason is required");
        this.status = NotificationDeliveryStatus.FAILED;
    }

    private void validateRecipient() {
        if (channel == NotificationChannel.EMAIL) {
            if (recipientEmail == null || recipientEmail.isBlank()) {
                throw new IllegalArgumentException("Email delivery requires a recipient email");
            }

            if (!recipientKey.equals(recipientEmail.trim().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Email recipient key does not match recipient email");
            }
        }

        if (channel == NotificationChannel.WEB_SOCKET) {
            if (recipientUserId == null) {
                throw new IllegalArgumentException("WebSocket delivery requires a recipient user id");
            }

            if (recipientEmail != null) {
                throw new IllegalArgumentException("WebSocket delivery cannot have a recipient email");
            }

            if (!recipientKey.equals(recipientUserId.toString())) {
                throw new IllegalArgumentException("WebSocket recipient key does not match recipient user id");
            }
        }
    }

    private void validateStatus() {
        if (channel == NotificationChannel.EMAIL && status == NotificationDeliveryStatus.SKIPPED) {
            throw new IllegalArgumentException("SKIPPED is not a valid e-mail delivery status");
        }

        if ((status == NotificationDeliveryStatus.ACCEPTED) != (acceptedAt != null)) {
            throw new IllegalArgumentException("acceptedAt must be present only for ACCEPTED deliveries");
        }
    }

    private void requireStatus(NotificationDeliveryStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Expected status " + expected + " but was " + status);
        }
    }

    private void requireChannel(NotificationChannel expected) {
        if (channel != expected) {
            throw new IllegalStateException("Expected channel " + expected + " but was " + channel);
        }
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(message);
        return value;
    }

    public UUID getId() { return id; }
    public Long getNotificationId() { return notificationId; }
    public UUID getEventId() { return eventId; }
    public NotificationChannel getChannel() { return channel; }
    public UUID getRecipientUserId() { return recipientUserId; }
    public String getRecipientEmail() { return recipientEmail; }
    public String getRecipientKey() { return recipientKey; }
    public String getSubject() { return subject; }
    public String getMessage() { return message; }
    public String getHtmlBody() { return htmlBody; }
    public NotificationDeliveryStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getAcceptedAt() { return acceptedAt; }
    public String getLastError() { return lastError; }
    public long getVersion() { return version; }


}
