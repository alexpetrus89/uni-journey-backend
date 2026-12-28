package com.alex.unijourneybackend.modules.course.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

/**
 * An administrator changed who teaches a course, one of its modules, or who coordinates an
 * integrated course. One event for the change: it concerns the professor who leaves and the one
 * who arrives, either of whom may be missing.
 *
 * @param moduleName          the module, null unless {@code role} is {@code MODULE}
 * @param previousProfessorId account of the professor who leaves, null if there was none
 * @param newProfessorId      account of the professor who arrives, null if the place stays empty
 */
public record CourseProfessorChangedEvent(
    UUID eventId,
    String courseName,
    String moduleName,
    Role role,
    UUID previousProfessorId,
    UUID newProfessorId,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "COURSE_PROFESSOR_CHANGED";

    public enum Role { TEACHER, COORDINATOR, MODULE }

    public CourseProfessorChangedEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(courseName, "courseName must not be null");
        Objects.requireNonNull(role, "role must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static CourseProfessorChangedEvent create(String courseName, String moduleName, Role role, UUID previousProfessorId, UUID newProfessorId) {
        return new CourseProfessorChangedEvent(UUID.randomUUID(), courseName, moduleName, role, previousProfessorId, newProfessorId, Instant.now());
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
