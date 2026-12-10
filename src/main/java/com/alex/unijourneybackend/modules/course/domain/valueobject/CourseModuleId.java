package com.alex.unijourneybackend.modules.course.domain.valueobject;

import java.util.UUID;

import com.alex.unijourneybackend.common.domain.guard.Guard;

/** Identity of a module of an integrated course. */
public record CourseModuleId(UUID id) {
    public CourseModuleId { Guard.notNull(id, "id must not be null"); }
    public static CourseModuleId newId() { return new CourseModuleId(UUID.randomUUID()); }
    public CourseModuleId(String id) { this(UUID.fromString(id)); }
    @Override public String toString() { return id.toString(); }
}
