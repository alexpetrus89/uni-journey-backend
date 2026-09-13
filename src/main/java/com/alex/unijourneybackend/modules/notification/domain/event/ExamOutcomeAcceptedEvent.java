package com.alex.unijourneybackend.modules.notification.domain.event;

import java.time.Instant;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

public record ExamOutcomeAcceptedEvent(
    String username,
    String studentId,
    String courseName,
    Integer grade,
    String payload,
    String type,
    Instant occurredAt
) implements DomainEvent {

    @Override
    public String getType() {
        return type;
    }

    @Override
    public String getPayload() {
        return payload;
    }

    @Override
    public Instant occurredAt() {
        return occurredAt;
    }
}
