package com.alex.unijourneybackend.modules.notification.domain.event;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.common.events.domain.model.NotificationMessageEvent;

public record FacultyNewsEvent(
    UUID eventId,
    String title,
    String message,
    List<RoleType> targetRoles,
    String degreeCourseName,
    Instant occurredAt
) implements NotificationMessageEvent {

    public static final String EVENT_TYPE = "FACULTY_NEWS";

    public FacultyNewsEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(title, "title must not be null");
        Objects.requireNonNull(message, "message must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");

        targetRoles = targetRoles == null ? null : List.copyOf(targetRoles);
    }

    public static FacultyNewsEvent create(
        String title,
        String message,
        List<RoleType> targetRoles,
        String degreeCourseName
    ) {
        return new FacultyNewsEvent(
            UUID.randomUUID(),
            title,
            message,
            targetRoles,
            degreeCourseName,
            Instant.now()
        );
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }


}