package com.alex.unijourneybackend.modules.student.domain.valueobject;

import java.util.UUID;

import com.alex.unijourneybackend.common.domain.guard.Guard;


/** Identity of a student career (one enrollment of an account in a degree course). */
public record CareerId(UUID id) {
    public CareerId { Guard.notNull(id, "id must not be null"); }
    public static CareerId newId() { return new CareerId(UUID.randomUUID()); }
    public CareerId(String id) { this(UUID.fromString(id)); }
    @Override public String toString() { return id.toString(); }


}
