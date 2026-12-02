package com.alex.unijourneybackend.modules.examination_outcome.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import com.alex.unijourneybackend.common.events.domain.model.NotificationMessageEvent;

public record ExamOutcomeEvent(
    UUID eventId,
    String username,
    String message,
    Instant occurredAt
) implements NotificationMessageEvent {

    public static final String EVENT_TYPE = "EXAM_OUTCOME";

    public ExamOutcomeEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(message, "message must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static ExamOutcomeEvent create(String username, String message) {
        return new ExamOutcomeEvent(
            UUID.randomUUID(),
            username,
            message,
            Instant.now()
        );
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }


}