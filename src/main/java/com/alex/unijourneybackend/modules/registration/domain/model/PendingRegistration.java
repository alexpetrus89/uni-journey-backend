package com.alex.unijourneybackend.modules.registration.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * A registration waiting for its e-mail confirmation. Only the hash of the link's token is kept.
 * It reserves nothing: e-mail and tax code are checked again when the account is created.
 */
public record PendingRegistration(
    Long id,
    String tokenHash,
    RegistrationData data,
    Instant createdAt,
    Instant expiresAt
) {

    /** How long the link in the e-mail works. */
    public static final Duration VALIDITY = Duration.ofHours(24);

    public PendingRegistration {
        Objects.requireNonNull(tokenHash, "tokenHash must not be null");
        Objects.requireNonNull(data, "data must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    }

    public static PendingRegistration create(String tokenHash, RegistrationData data, Instant now) {
        return new PendingRegistration(null, tokenHash, data, now, now.plus(VALIDITY));
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }


}
