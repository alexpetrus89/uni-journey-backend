package com.alex.unijourneybackend.infrastructure.events.outbox;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "OUTBOX_MESSAGE", schema = "events")
@Access(AccessType.FIELD)
public class OutboxMessage {

    private static final long RETRY_BACKOFF_STEP_SECONDS = 5L;

    // =========================
    // Instance Variables
    // =========================
    @Id
    private UUID id;

    @Column(nullable = false)
    private String eventType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "event_key", unique = true, nullable = false)
    private String eventKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OutboxMessageStatus status;

    @Column(nullable = false)
    private int retryCount;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant lastAttemptAt;

    @Column(nullable = false)
    private Instant nextAttemptAt;


    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    @Version
    private Long version;

    protected OutboxMessage() {}

    /**
     * @param eventType semantic event type (e.g. "EXAM_OUTCOME")
     * @param payload serialized event (JSON)
     * @param eventKey deterministic key used for idempotency
     */
    public static OutboxMessage create(String eventType, String payload, String eventKey) {
        Instant now = Instant.now();
        OutboxMessage message = new OutboxMessage();
        message.id = UUID.randomUUID();
        message.eventType = Objects.requireNonNull(eventType);
        message.payload = Objects.requireNonNull(payload);
        message.eventKey = Objects.requireNonNull(eventKey);
        message.status = OutboxMessageStatus.PENDING;
        message.retryCount = 0;
        message.createdAt = now;
        message.nextAttemptAt = now;
        return message;
    }

    // ---- comandi di dominio (no setter esposti a caso) ----

    public void markProcessing() {
        this.status = OutboxMessageStatus.PROCESSING;
        this.lastAttemptAt = Instant.now();
    }

    public void markSent() {
        this.status = OutboxMessageStatus.SENT;
    }

    public void markFailed(String errorMessage) {
        this.status = OutboxMessageStatus.FAILED;
        this.errorMessage = errorMessage;
    }

    public void scheduleRetry(String errorMessage) {
        this.retryCount++;
        this.errorMessage = errorMessage;
        this.status = OutboxMessageStatus.PENDING;
        this.nextAttemptAt = Instant.now().plusSeconds(RETRY_BACKOFF_STEP_SECONDS * retryCount);
    }

    public boolean hasExceededRetryLimit(int maxRetries) {
        return this.retryCount >= maxRetries;
    }

    // ---- getters ----
    public UUID getId() { return id; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public String getEventKey() { return eventKey; }
    public OutboxMessageStatus getStatus() { return status; }
    public int getRetryCount() { return retryCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getErrorMessage() { return errorMessage; }
    public Long getVersion() { return version; }


}