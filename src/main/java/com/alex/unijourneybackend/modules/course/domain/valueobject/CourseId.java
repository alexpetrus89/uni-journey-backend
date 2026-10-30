package com.alex.unijourneybackend.modules.course.domain.valueobject;

import java.util.UUID;

import com.alex.unijourneybackend.common.validation.guard.Guard;


public record CourseId(UUID id) {
    public CourseId { Guard.notNull(id, "id must not be null"); }
    public static CourseId newId() { return new CourseId(UUID.randomUUID()); }
    public CourseId(String id) { this(UUID.fromString(id)); }
    public UUID getId() { return id; }
    @Override public String toString() { return id.toString(); }


}

