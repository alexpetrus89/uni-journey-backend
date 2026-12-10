package com.alex.unijourneybackend.modules.examination_appeal.domain.event;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

/** A new exam session for a course the student can book. Data only. */
public record ExamAppealScheduledEvent(
    UUID eventId,
    String username,
    String courseName,
    LocalDateTime date,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "EXAM_APPEAL_SCHEDULED";

    public ExamAppealScheduledEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(courseName, "courseName must not be null");
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static ExamAppealScheduledEvent create(String username, String courseName, LocalDateTime date) {
        return new ExamAppealScheduledEvent(UUID.randomUUID(), username, courseName, date, Instant.now());
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
