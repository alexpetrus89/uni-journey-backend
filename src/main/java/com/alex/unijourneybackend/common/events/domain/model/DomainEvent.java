package com.alex.unijourneybackend.common.events.domain.model;

import java.time.Instant;
import java.util.UUID;

public interface DomainEvent {

    /**
     * The id of the event
     * @return the id of the event
     */
    UUID eventId();

    /**
     * The time the event occurred.
     * @return the time the event occurred
     */
    Instant occurredAt();

    /**
     * The type of the event
     * @return the type of the event
     */
    String eventType();


}
