package com.alex.unijourneybackend.common.events.application.dto;

import java.util.Objects;
import java.util.UUID;

/**
 * A domain event as received by a consumer, independent of the transport used to deliver it.
 *
 * @param type semantic event type (e.g. "EXAM_OUTCOME")
 * @param eventId unique event id, usable by consumers for idempotency
 * @param payload serialized event (JSON)
 */
public record DomainEventEnvelope(String type, UUID eventId, String payload) {

    public DomainEventEnvelope {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(eventId, "event Id must not be null");
        Objects.requireNonNull(payload, "payload must not be null");


        if (type.isBlank())
            throw new IllegalArgumentException("type must not be blank");

        if (payload.isBlank())
            throw new IllegalArgumentException("payload must not be blank");
    }


}