package com.alex.unijourneybackend.infrastructure.events.outbox;

import java.util.UUID;

/** Immutable snapshot of an outbox message claimed by the relay, detached from JPA. */
public record ClaimedMessage(UUID id, String eventType, UUID eventId, String payload, UUID claimToken, String traceParent) {

    static ClaimedMessage from(OutboxMessage message) {
        return new ClaimedMessage(
            message.getId(),
            message.getEventType(),
            message.getEventId(),
            message.getPayload(),
            message.getClaimToken(),
            message.getTraceParent()
        );
    }


}
