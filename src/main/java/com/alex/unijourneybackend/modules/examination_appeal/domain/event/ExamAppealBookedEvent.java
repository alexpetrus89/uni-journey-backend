package com.alex.unijourneybackend.modules.examination_appeal.domain.event;


import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;


public record ExamAppealBookedEvent(
    UUID eventId,
    String username,
    String studentId,
    String courseName,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "EXAM_APPEAL_BOOKED";

    public ExamAppealBookedEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(studentId, "studentId must not be null");
        Objects.requireNonNull(courseName, "courseName must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static ExamAppealBookedEvent create(
        String username,
        String studentId,
        String courseName
    ) {
        return new ExamAppealBookedEvent(
            UUID.randomUUID(),
            username,
            studentId,
            courseName,
            Instant.now()
        );
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }


}