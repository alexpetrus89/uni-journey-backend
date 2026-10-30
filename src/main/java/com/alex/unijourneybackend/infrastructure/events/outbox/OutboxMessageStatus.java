package com.alex.unijourneybackend.infrastructure.events.outbox;

public enum OutboxMessageStatus {
    PENDING,
    PROCESSING,
    SENT,
    FAILED
}
