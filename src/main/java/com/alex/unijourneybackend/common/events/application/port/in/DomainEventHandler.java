package com.alex.unijourneybackend.common.events.application.port.in;

import org.springframework.lang.NonNull;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;

/**
 * Inbound port implemented by every consumer interested in a domain event.
 * Multiple handlers may be registered for the same event type.
 * Delivery is at-least-once: implementations must be idempotent (see {@link DomainEventEnvelope#key()}).
 */
public interface DomainEventHandler {

    /** The event type this handler is interested in. */
    String eventType();

    void handle(@NonNull DomainEventEnvelope event);


}
