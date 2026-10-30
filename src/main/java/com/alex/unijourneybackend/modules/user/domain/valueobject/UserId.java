package com.alex.unijourneybackend.modules.user.domain.valueobject;

import java.util.UUID;

import com.alex.unijourneybackend.common.validation.guard.Guard;

public record UserId(UUID id) {

    public UserId { Guard.notNull(id, "id must not be null"); }
    public static UserId newId() { return new UserId(UUID.randomUUID()); }
    public UserId(String id) { this(UUID.fromString(id)); }
    @Override public String toString() { return id.toString(); }


}
