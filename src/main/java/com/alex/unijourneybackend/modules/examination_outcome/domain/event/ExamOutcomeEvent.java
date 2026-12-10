package com.alex.unijourneybackend.modules.examination_outcome.domain.event;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

/**
 * A professor recorded a student's result. Data only: the notification wording is in
 * {@code mail/messages.properties}.
 *
 * @param grade      null when the student was absent
 * @param withHonors cum laude (only with a grade)
 */
public record ExamOutcomeEvent(
    UUID eventId,
    String username,
    String courseName,
    LocalDate examDate,
    boolean present,
    Integer grade,
    boolean withHonors,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "EXAM_OUTCOME";

    public ExamOutcomeEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(courseName, "courseName must not be null");
        Objects.requireNonNull(examDate, "examDate must not be null");
        if (present) Objects.requireNonNull(grade, "grade must not be null when present");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static ExamOutcomeEvent create(
        String username,
        String courseName,
        LocalDate examDate,
        boolean present,
        Integer grade,
        boolean withHonors
    ) {
        return new ExamOutcomeEvent(
            UUID.randomUUID(),
            username,
            courseName,
            examDate,
            present,
            present ? grade : null,
            present && withHonors,
            Instant.now()
        );
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
