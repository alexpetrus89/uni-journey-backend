package com.alex.unijourneybackend.infrastructure.events.outbox;

import java.util.UUID;

/** Immutable snapshot of an outbox message claimed by the relay, detached from JPA. */
public record ClaimedMessage(UUID id, String eventType, String eventKey, String payload) {

    @SuppressWarnings("unused")
    static ClaimedMessage from(OutboxMessage message) {
        return new ClaimedMessage(
            message.getId(), message.getEventType(), message.getEventKey(), message.getPayload());
    }


}
