package com.alex.unijourneybackend.modules.mfa.application.api;

import java.io.Serializable;
import java.time.Instant;

/**
 * The random value an authenticator signs. The caller keeps it on the server between the two halves
 * of a ceremony and gives it back once: an answer signed for another challenge, purpose or moment
 * is refused.
 */
public record PasskeyChallenge(Purpose purpose, String value, Instant expiresAt) implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Purpose { REGISTRATION, VERIFICATION }

    public boolean validFor(Purpose wanted, Instant now) { return purpose == wanted && now.isBefore(expiresAt); }
}
