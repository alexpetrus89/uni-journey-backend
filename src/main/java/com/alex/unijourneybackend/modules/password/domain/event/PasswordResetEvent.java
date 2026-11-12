package com.alex.unijourneybackend.modules.password.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

public record PasswordResetEvent(
    UUID eventId,
    String userId,
    String username,
    RoleType role,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "PASSWORD_RESET";

    public static PasswordResetEvent create(String userId, String username, RoleType role) {
        return new PasswordResetEvent(UUID.randomUUID(), userId, username, role, Instant.now());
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