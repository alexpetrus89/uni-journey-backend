package com.alex.unijourneybackend.modules.password.domain.model;

import java.time.LocalDateTime;
import java.time.ZoneId;

import com.alex.unijourneybackend.common.validation.guard.Guard;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public final class PasswordResetToken {

    private final String token;
    private final UserId userId;      // riferimento per id: User è un altro aggregato
    private final LocalDateTime expiryDate;
    private boolean used;

    // Creazione
    public PasswordResetToken(String token, UserId userId, int expiryMinutes) {
        Guard.hasText(token, "token must not be blank");
        Guard.notNull(userId, "userId must not be null");
        Guard.isTrue(expiryMinutes > 0, "expiryMinutes must be positive");
        this.token = token;
        this.userId = userId;
        this.expiryDate = LocalDateTime.now(ZoneId.systemDefault()).plusMinutes(expiryMinutes);
        this.used = false;
    }

    private PasswordResetToken(String token, UserId userId, LocalDateTime expiryDate, boolean used) {
        this.token = token;
        this.userId = userId;
        this.expiryDate = expiryDate;
        this.used = used;
    }

    // Ricostruzione dalla persistenza
    public static PasswordResetToken restore(String token, UserId userId, LocalDateTime expiryDate, boolean used) {
        return new PasswordResetToken(token, userId, expiryDate, used);
    }

    public String token() { return token; }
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