package com.alex.unijourneybackend.modules.degree_change.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

/**
 * A student submitted a request to change degree course: the professors who evaluate those of the destination are told.
 * Who they are is read when the event is handled.
 *
 * @param accountId     the student, who is never asked to evaluate their own request
 * @param destinationId the degree course asked for
 */
public record DegreeChangeSubmittedEvent(UUID eventId, UUID accountId, UUID destinationId, String destination, Instant occurredAt)
    implements DomainEvent {

    public static final String EVENT_TYPE = "DEGREE_CHANGE_SUBMITTED";

    public DegreeChangeSubmittedEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(destinationId, "destinationId must not be null");
        Objects.requireNonNull(destination, "destination must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static DegreeChangeSubmittedEvent create(UUID accountId, UUID destinationId, String destination, Instant now) {
        return new DegreeChangeSubmittedEvent(UUID.randomUUID(), accountId, destinationId, destination, now);
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
