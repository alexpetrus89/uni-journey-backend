package com.alex.unijourneybackend.modules.examination_outcome.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

public record ExamOutcomeResolvedEvent(
    UUID eventId,
    String username,
    String studentId,
    String courseName,
    /** The student's note when closing the result; null when there is none. */
    String note,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "EXAM_OUTCOME_RESOLVED";

    public ExamOutcomeResolvedEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(studentId, "studentId must not be null");
        Objects.requireNonNull(courseName, "courseName must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static ExamOutcomeResolvedEvent create(
        String username,
        String studentId,
        String courseName,
        String note
    ) {
        return new ExamOutcomeResolvedEvent(
            UUID.randomUUID(),
            username,
            studentId,
            courseName,
            note,
            Instant.now()
        );
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }


}