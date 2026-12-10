
package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.time.Instant;
import java.util.UUID;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;
import com.alex.unijourneybackend.modules.notification.domain.valueobject.NotificationDeliveryStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(
    schema = "communication",
    name = "notification_delivery"
)
public class NotificationDeliveryJpaEntity {

    @Id
    private UUID id;

    @Column(name = "notification_id")
    private Long notificationId;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 30)
    private NotificationChannel channel;

    @Column(name = "recipient_user_id")
    private UUID recipientUserId;

    @Column(name = "recipient_email", length = 320)
    private String recipientEmail;

    @Column(name = "recipient_key", nullable = false, length = 320)
    private String recipientKey;

    @Column(name = "subject", nullable = false)
    private String subject;

    @Column(name = "message", nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "html_body", columnDefinition = "TEXT")
    private String htmlBody;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private NotificationDeliveryStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected NotificationDeliveryJpaEntity() {}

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

    public void updateFromDomain(NotificationDelivery delivery) {
        this.id = delivery.getId();
        this.notificationId = delivery.getNotificationId();
        this.eventId = delivery.getEventId();
        this.channel = delivery.getChannel();
        this.recipientUserId = delivery.getRecipientUserId();
        this.recipientEmail = delivery.getRecipientEmail();
        this.recipientKey = delivery.getRecipientKey();
        this.subject = delivery.getSubject();
        this.message = delivery.getMessage();
        this.htmlBody = delivery.getHtmlBody();
        this.status = delivery.getStatus();
        this.createdAt = delivery.getCreatedAt();
        this.nextAttemptAt = delivery.getNextAttemptAt();
        this.lastAttemptAt = delivery.getLastAttemptAt();
        this.acceptedAt = delivery.getAcceptedAt();
        this.lastError = delivery.getLastError();
    }


}
