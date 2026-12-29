package com.alex.unijourneybackend.modules.user.domain.valueobject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** @param lockedUntil end of the pause left by wrong passwords, null without one */
public record AccountState(boolean enabled, Instant lockedUntil, LocalDate credentialsExpirationDate) {

    public static AccountState active() { return new AccountState(true, null, null); }
    public AccountState lockUntil(Instant end) { return new AccountState(enabled, end, credentialsExpirationDate); }
    public AccountState unlock() { return new AccountState(enabled, null, credentialsExpirationDate); }
    public AccountState disable() { return new AccountState(false, lockedUntil, credentialsExpirationDate); }
    public AccountState withExpiration(LocalDate date) { return new AccountState(enabled, lockedUntil, date); }
    public boolean isEnabled() { return enabled; }
    public boolean isLocked() { return lockedUntil != null && Instant.now().isBefore(lockedUntil); }
    public boolean credentialsValid() {
        return credentialsExpirationDate == null || LocalDate.now(ZoneId.systemDefault()).isBefore(credentialsExpirationDate);
    }


}
