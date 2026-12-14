package com.alex.unijourneybackend.modules.user.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/**
 * A new account. {@code passwordSetupRequired}: created by an administrator without a password,
 * the holder chooses it from a link sent by e-mail (null in events recorded before the flag).
 */
public record UserRegisteredEvent(
    UUID eventId,
    String userId,
    String username,
    RoleType role,
    Boolean passwordSetupRequired,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "USER_REGISTERED";

    public UserRegisteredEvent {
        Objects.requireNonNull(userId);
        Objects.requireNonNull(username);
        Objects.requireNonNull(role);
    }

    public static UserRegisteredEvent create(String userId, String username, RoleType role) {
        return new UserRegisteredEvent(UUID.randomUUID(), userId, username, role, false, Instant.now());
    }

    /** The same event, for an account whose holder still has to choose the password. */
    public UserRegisteredEvent withPasswordSetupRequired() {
        return new UserRegisteredEvent(eventId, userId, username, role, true, occurredAt);
    }

    public boolean requiresPasswordSetup() {
        return Boolean.TRUE.equals(passwordSetupRequired);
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