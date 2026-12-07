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

    @Column(name = "event_id", unique = true, nullable = false)
    private UUID eventId;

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

    @Column(name = "claim_token")
    private UUID claimToken;

    /** W3C traceparent of the transaction that stored the event; null when it wasn't traced. */
    @Column(name = "trace_parent", length = 55)
    private String traceParent;

    @Version
    private Long version;

    protected OutboxMessage() {}

    /**
     * @param eventType semantic event type (e.g. "EXAM_OUTCOME")
     * @param payload serialized event (JSON)
     * @param eventId stable identifier assigned to the domain event
     */
    public static OutboxMessage create(String eventType, String payload, UUID eventId) {
        return create(eventType, payload, eventId, null);
    }

    /** @param traceParent W3C traceparent to hand on to the consumers, or null */
    public static OutboxMessage create(String eventType, String payload, UUID eventId, String traceParent) {

        Objects.requireNonNull(eventType, "eventType cannot be null");
        Objects.requireNonNull(payload, "payload cannot be null");
        Objects.requireNonNull(eventId, "eventId cannot be null");

        if (eventType.isBlank())
            throw new IllegalArgumentException("eventType cannot be blank");


        if (payload.isBlank())
            throw new IllegalArgumentException("payload cannot be blank");

        Instant now = Instant.now();
        OutboxMessage message = new OutboxMessage();
        message.id = UUID.randomUUID();
        message.eventType = Objects.requireNonNull(eventType);
        message.payload = Objects.requireNonNull(payload);
        message.eventId = Objects.requireNonNull(eventId);
        message.status = OutboxMessageStatus.PENDING;
        message.traceParent = traceParent;
        message.retryCount = 0;
        message.createdAt = now;
        message.nextAttemptAt = now;
        return message;
    }

    // ---- comandi di dominio (no setter esposti a caso) ----

    public void markProcessing() {
        this.status = OutboxMessageStatus.PROCESSING;
        this.lastAttemptAt = Instant.now();
        this.claimToken = UUID.randomUUID();
    }

    public void markSent() {
        requireProcessing();
        this.status = OutboxMessageStatus.SENT;
        this.claimToken = null;
    }

    public void markFailed(String errorMessage) {
        requireProcessing();
        this.status = OutboxMessageStatus.FAILED;
        this.errorMessage = errorMessage;
        this.claimToken = null;
    }

    public void scheduleRetry(String errorMessage) {
        requireProcessing();
        this.retryCount++;
        this.errorMessage = errorMessage;
        this.status = OutboxMessageStatus.PENDING;
        this.nextAttemptAt = Instant.now().plusSeconds(RETRY_BACKOFF_STEP_SECONDS * retryCount);
        this.claimToken = null;
    }

    public boolean hasExceededRetryLimit(int maxRetries) {
        return this.retryCount >= maxRetries;
    }

    // ---- getters ----
    public UUID getId() { return id; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public UUID getEventId() { return eventId; }
    public OutboxMessageStatus getStatus() { return status; }

    public String getTraceParent() { return traceParent; }
    public int getRetryCount() { return retryCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getErrorMessage() { return errorMessage; }
    public UUID getClaimToken() { return claimToken; }
    public Long getVersion() { return version; }


    private void requireProcessing() {
        if (this.status != OutboxMessageStatus.PROCESSING)
            throw new IllegalStateException(  "Outbox message must be PROCESSING");
    }


}