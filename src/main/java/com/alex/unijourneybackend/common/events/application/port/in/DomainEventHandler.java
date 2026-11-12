package com.alex.unijourneybackend.common.events.application.port.in;

import org.springframework.lang.NonNull;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;


/**
 * Inbound port implemented by every consumer interested in a domain event.
 *
 * Multiple handlers may be registered for the same event type.
 *
 * Event delivery is at-least-once. Implementations must guarantee
 * idempotent processing using the event ID.
 */
public interface DomainEventHandler {

    /**
     * Stable identifier of this handler.
     */
    String consumerName();

    /**
     * The event type this handler is interested in.
     * @return event type
     */
    String eventType();

    /**
     * Handles the event.
     *
     * @param event envelope containing the event type, ID and payload
     */
    void handle(@NonNull DomainEventEnvelope event);


}