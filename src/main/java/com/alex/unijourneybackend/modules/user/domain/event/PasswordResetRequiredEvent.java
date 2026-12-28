package com.alex.unijourneybackend.modules.user.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

/**
 * An administrator started a password reset: the old password no longer works and the holder is
 * sent a link to choose a new one. The event carries no link and no token.
 */
public record PasswordResetRequiredEvent(
    UUID eventId,
    String userId,
    String username,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "PASSWORD_RESET_REQUIRED";

    public PasswordResetRequiredEvent {
        Objects.requireNonNull(userId);
        Objects.requireNonNull(username);
    }

    public static PasswordResetRequiredEvent create(String userId, String username) {
        return new PasswordResetRequiredEvent(UUID.randomUUID(), userId, username, Instant.now());
    }

    @Override
    public String eventType() { return EVENT_TYPE; }

    @Override
    public Instant occurredAt() { return occurredAt; }
}
