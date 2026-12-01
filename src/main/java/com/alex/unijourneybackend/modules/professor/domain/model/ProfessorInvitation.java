package com.alex.unijourneybackend.modules.professor.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.domain.exception.InvalidInvitationException;
import com.alex.unijourneybackend.common.validation.guard.Guard;

/**
 * Invito di un admin a registrarsi come professore. Il codice in chiaro non viene mai salvato:
 * si conserva solo il suo hash. L'invito e' monouso, scade e vale solo per l'indirizzo
 * email per cui e' stato emesso.
 */
public final class ProfessorInvitation {

    private final UUID id;
    private final String codeHash;
    private final String email;
    private final String issuedBy;
    private final Instant createdAt;
    private final Instant expiresAt;
    private Instant usedAt;

    private ProfessorInvitation(UUID id, String codeHash, String email, String issuedBy,
                                Instant createdAt, Instant expiresAt, Instant usedAt) {
        this.id = id;
        this.codeHash = codeHash;
        this.email = email;
        this.issuedBy = issuedBy;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.usedAt = usedAt;
    }

    /** Emissione di un nuovo invito. */
    public static ProfessorInvitation issue(String codeHash, String email, String issuedBy, Instant now, Duration validity) {
        Guard.hasText(codeHash, "codeHash must not be blank");
        Guard.hasText(email, "email must not be blank");
        Guard.hasText(issuedBy, "issuedBy must not be blank");
        Guard.notNull(now, "now must not be null");
        Guard.isTrue(validity != null && !validity.isNegative() && !validity.isZero(), "validity must be positive");

        return new ProfessorInvitation(UUID.randomUUID(), codeHash, normalizeEmail(email), issuedBy,
            now, now.plus(validity), null);
    }

    /** Ricostruzione dalla persistenza. */
    public static ProfessorInvitation restore(UUID id, String codeHash, String email, String issuedBy,
                                              Instant createdAt, Instant expiresAt, Instant usedAt) {
        return new ProfessorInvitation(id, codeHash, email, issuedBy, createdAt, expiresAt, usedAt);
    }

    public boolean isRedeemableBy(String candidateEmail, Instant now) {
        return usedAt == null
            && now.isBefore(expiresAt)
            && candidateEmail != null
            && email.equals(normalizeEmail(candidateEmail));
    }

    /** Consuma l'invito: dopo questa chiamata non e' piu' utilizzabile. */
    public void redeem(String candidateEmail, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (!isRedeemableBy(candidateEmail, now))
            throw new InvalidInvitationException();
        this.usedAt = now;
    }

    private static String normalizeEmail(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    public UUID id() { return id; }
    public String codeHash() { return codeHash; }
    public String email() { return email; }
    public String issuedBy() { return issuedBy; }
    public Instant createdAt() { return createdAt; }
    public Instant expiresAt() { return expiresAt; }
    public Instant usedAt() { return usedAt; }
}
