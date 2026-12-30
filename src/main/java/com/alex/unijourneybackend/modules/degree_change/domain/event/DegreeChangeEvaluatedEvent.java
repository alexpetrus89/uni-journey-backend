package com.alex.unijourneybackend.modules.degree_change.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

/**
 * A professor accepted or rejected a request to change degree course: the student is told.
 *
 * @param username the student's account
 * @param note     what the professor wrote, null if nothing
 */
public record DegreeChangeEvaluatedEvent(UUID eventId, String username, String destination, boolean accepted, String note, Instant occurredAt)
    implements DomainEvent {

    public static final String EVENT_TYPE = "DEGREE_CHANGE_EVALUATED";

    public DegreeChangeEvaluatedEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(destination, "destination must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static DegreeChangeEvaluatedEvent create(String username, String destination, boolean accepted, String note, Instant now) {
        return new DegreeChangeEvaluatedEvent(UUID.randomUUID(), username, destination, accepted, note, now);
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
