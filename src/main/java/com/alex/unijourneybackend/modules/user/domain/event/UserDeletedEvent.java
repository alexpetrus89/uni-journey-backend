package com.alex.unijourneybackend.modules.user.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

public record UserDeletedEvent(
    UUID eventId,
    String userId,
    String username,
    RoleType role,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "USER_DELETED";

    public UserDeletedEvent {
        Objects.requireNonNull(userId);
        Objects.requireNonNull(username);
        Objects.requireNonNull(role);
    }

    public static UserDeletedEvent create(String userId, String username, RoleType role) {
        return new UserDeletedEvent(UUID.randomUUID(), userId, username, role, Instant.now());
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
