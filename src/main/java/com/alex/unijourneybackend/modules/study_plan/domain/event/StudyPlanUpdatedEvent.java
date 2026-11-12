package com.alex.unijourneybackend.modules.study_plan.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

public record StudyPlanUpdatedEvent(
    UUID eventId,
    String username,
    String studentId,
    String courseRemoved,
    String courseAdded,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "STUDY_PLAN_UPDATED";

    public StudyPlanUpdatedEvent {
        Objects.requireNonNull(eventId, "eventId cannot be null");
        Objects.requireNonNull(username, "username cannot be null");
        Objects.requireNonNull(studentId, "studentId cannot be null");
        Objects.requireNonNull(courseRemoved, "courseRemoved cannot be null");
        Objects.requireNonNull(courseAdded, "courseAdded cannot be null");
        Objects.requireNonNull(occurredAt, "occurredAt cannot be null");
    }

    public static StudyPlanUpdatedEvent create(UUID eventId, String username, String studentId, String courseRemoved, String courseAdded) {
        return new StudyPlanUpdatedEvent(eventId, username, studentId, courseRemoved, courseAdded, Instant.now());
    }


    @Override
    public String eventType() {
        return EVENT_TYPE;
    }

    @Override
    public Instant occurredAt() {
        return occurredAt;
    }


}
