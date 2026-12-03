package com.alex.unijourneybackend.modules.user.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/** A locked account can sign in again. Recorded only on an actual locked -> unlocked transition. */
public record AccountUnlockedEvent(
    UUID eventId,
    String userId,
    String username,
    RoleType role,
    Reason reason,
    Instant occurredAt
) implements DomainEvent {

    public static final String EVENT_TYPE = "ACCOUNT_UNLOCKED";

    /** What lifted the lock (decides the wording of the notification). */
    public enum Reason {
        /** An administrator unlocked the account; the password is unchanged. */
        ADMINISTRATOR,
        /** An administrator set a new password, which also unlocks the account. */
        ADMINISTRATOR_SET_PASSWORD,
        /** The holder completed a password reset from the e-mail link. */
        PASSWORD_RESET
    }

    public AccountUnlockedEvent {
        Objects.requireNonNull(userId);
        Objects.requireNonNull(username);
        Objects.requireNonNull(role);
        Objects.requireNonNull(reason);
    }

    public static AccountUnlockedEvent create(String userId, String username, RoleType role, Reason reason) {
        return new AccountUnlockedEvent(UUID.randomUUID(), userId, username, role, reason, Instant.now());
    }

    @Override
    public String eventType() { return EVENT_TYPE; }

    @Override
    public Instant occurredAt() { return occurredAt; }
}
