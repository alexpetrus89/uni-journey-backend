package com.alex.unijourneybackend.common.events.application.dto;

import java.util.Objects;

/**
 * A domain event as received by a consumer, independent of the transport used to deliver it.
 *
 * @param type semantic event type (e.g. "EXAM_OUTCOME")
 * @param key deterministic event key, usable by consumers for idempotency
 * @param payload serialized event (JSON)
 */
public record DomainEventEnvelope(String type, String key, String payload) {

    public DomainEventEnvelope {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
    }


}