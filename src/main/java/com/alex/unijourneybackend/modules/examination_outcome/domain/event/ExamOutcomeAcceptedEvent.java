package com.alex.unijourneybackend.modules.examination_outcome.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

public record ExamOutcomeAcceptedEvent(
    UUID eventId,
    String username,
    String studentId,
    String courseName,
    Integer grade,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "EXAMINATION_ACCEPTED";

    public ExamOutcomeAcceptedEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(studentId, "studentId must not be null");
        Objects.requireNonNull(courseName, "courseName must not be null");
        Objects.requireNonNull(grade, "grade must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static ExamOutcomeAcceptedEvent create(
        String username,
        String studentId,
        String courseName,
        Integer grade
    ) {
        return new ExamOutcomeAcceptedEvent(
            UUID.randomUUID(),
            username,
            studentId,
            courseName,
            grade,
            Instant.now()
        );
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }


}