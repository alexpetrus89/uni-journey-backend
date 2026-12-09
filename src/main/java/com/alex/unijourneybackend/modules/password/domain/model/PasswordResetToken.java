package com.alex.unijourneybackend.modules.password.domain.model;

import java.time.LocalDateTime;
import java.time.ZoneId;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public final class PasswordResetToken {

    /** Hex SHA-256 of the token sent by e-mail: the token itself is never kept. */
    private final String tokenHash;
    private final UserId userId;      // riferimento per id: User è un altro aggregato
    private final LocalDateTime expiryDate;
    private boolean used;

    // Creazione
    public PasswordResetToken(String tokenHash, UserId userId, int expiryMinutes) {
        Guard.hasText(tokenHash, "tokenHash must not be blank");
        Guard.notNull(userId, "userId must not be null");
        Guard.isTrue(expiryMinutes > 0, "expiryMinutes must be positive");
        this.tokenHash = tokenHash;
        this.userId = userId;
        this.expiryDate = LocalDateTime.now(ZoneId.systemDefault()).plusMinutes(expiryMinutes);
        this.used = false;
    }

    private PasswordResetToken(String tokenHash, UserId userId, LocalDateTime expiryDate, boolean used) {
        this.tokenHash = tokenHash;
        this.userId = userId;
        this.expiryDate = expiryDate;
        this.used = used;
    }

    // Ricostruzione dalla persistenza
    public static PasswordResetToken restore(String tokenHash, UserId userId, LocalDateTime expiryDate, boolean used) {
        return new PasswordResetToken(tokenHash, userId, expiryDate, used);
    }

    public String tokenHash() { return tokenHash; }
    public UserId userId() { return userId; }
    public LocalDateTime expiryDate() { return expiryDate; }
    public boolean isUsed() { return used; }

    public boolean isExpired() {
        return LocalDateTime.now(ZoneId.systemDefault()).isAfter(expiryDate);
    }

    /** Non ancora usato e non scaduto. */
    public boolean isUsable() { return !used && !isExpired(); }

    public void markUsed() { used = true; }


}