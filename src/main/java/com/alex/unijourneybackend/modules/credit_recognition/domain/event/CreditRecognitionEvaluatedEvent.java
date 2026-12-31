package com.alex.unijourneybackend.modules.credit_recognition.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

/**
 * A professor evaluated the credits a student had already earned: the student is told.
 *
 * @param username   the student's account
 * @param recognized whether any exam entered the new booklet
 * @param note       what the professor wrote, null if nothing
 */
public record CreditRecognitionEvaluatedEvent(UUID eventId, String username, String degreeCourse, boolean recognized, String note, Instant occurredAt)
    implements DomainEvent {

    public static final String EVENT_TYPE = "CREDIT_RECOGNITION_EVALUATED";

    public CreditRecognitionEvaluatedEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(degreeCourse, "degreeCourse must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static CreditRecognitionEvaluatedEvent create(String username, String degreeCourse, boolean recognized, String note, Instant now) {
        return new CreditRecognitionEvaluatedEvent(UUID.randomUUID(), username, degreeCourse, recognized, note, now);
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
