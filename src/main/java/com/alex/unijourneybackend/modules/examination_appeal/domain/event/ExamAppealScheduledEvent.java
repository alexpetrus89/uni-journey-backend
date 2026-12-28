package com.alex.unijourneybackend.modules.examination_appeal.domain.event;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

/**
 * A professor published an appeal. One event per appeal, data only: who is told is worked out by
 * the consumer, so publishing costs the professor the same with ten students or a thousand.
 *
 * @param moduleName the module examined, null for a course examined as a whole
 */
public record ExamAppealScheduledEvent(
    UUID eventId,
    Long appealId,
    String courseName,
    String moduleName,
    LocalDate date,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "EXAM_APPEAL_SCHEDULED";

    public ExamAppealScheduledEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(appealId, "appealId must not be null");
        Objects.requireNonNull(courseName, "courseName must not be null");
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static ExamAppealScheduledEvent create(Long appealId, String courseName, String moduleName, LocalDate date) {
        return new ExamAppealScheduledEvent(UUID.randomUUID(), appealId, courseName, moduleName, date, Instant.now());
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
