package com.alex.unijourneybackend.modules.credit_recognition.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

/**
 * A student enrolled in a second master that has exams they passed in another: a file on the credits already earned was opened. The student
 * is told, and the professors who evaluate those of the degree course. Who they are is read when the event is handled.
 *
 * @param accountId      the student, who is never asked to evaluate their own file
 * @param degreeCourseId the new degree course
 */
public record CreditRecognitionOpenedEvent(UUID eventId, UUID accountId, UUID degreeCourseId, String degreeCourse, Instant occurredAt)
    implements DomainEvent {

    public static final String EVENT_TYPE = "CREDIT_RECOGNITION_OPENED";

    public CreditRecognitionOpenedEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(degreeCourseId, "degreeCourseId must not be null");
        Objects.requireNonNull(degreeCourse, "degreeCourse must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static CreditRecognitionOpenedEvent create(UUID accountId, UUID degreeCourseId, String degreeCourse, Instant now) {
        return new CreditRecognitionOpenedEvent(UUID.randomUUID(), accountId, degreeCourseId, degreeCourse, now);
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
