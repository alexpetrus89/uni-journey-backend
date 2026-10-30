package com.alex.unijourneybackend.modules.degree_course.domain.valueobject;

import java.util.UUID;

import com.alex.unijourneybackend.common.validation.guard.Guard;


public record DegreeCourseId(UUID id) {
    public DegreeCourseId { Guard.notNull(id, "id must not be null"); }
    public static DegreeCourseId newId() { return new DegreeCourseId(UUID.randomUUID()); }
    public DegreeCourseId(String id) { this(UUID.fromString(id)); }
    public UUID getId() { return id; }
    @Override public String toString() { return id.toString(); }


}

