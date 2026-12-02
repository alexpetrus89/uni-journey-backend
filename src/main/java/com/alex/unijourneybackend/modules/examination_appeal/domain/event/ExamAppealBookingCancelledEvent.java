package com.alex.unijourneybackend.modules.examination_appeal.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import com.alex.unijourneybackend.common.events.domain.model.NotificationMessageEvent;

public record ExamAppealBookingCancelledEvent(
    UUID eventId,
    String username,
    String studentId,
    String courseName,
    String message,
    Instant occurredAt
) implements NotificationMessageEvent {

    public static final String EVENT_TYPE = "EXAM_APPEAL_BOOKING_CANCELLED";

    public ExamAppealBookingCancelledEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(studentId, "studentId must not be null");
        Objects.requireNonNull(courseName, "courseName must not be null");
        Objects.requireNonNull(message, "message must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static ExamAppealBookingCancelledEvent create(
        String username,
        String studentId,
        String courseName,
        String message
    ) {
        return new ExamAppealBookingCancelledEvent(
            UUID.randomUUID(),
            username,
            studentId,
            courseName,
            message,
            Instant.now()
        );
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }


}