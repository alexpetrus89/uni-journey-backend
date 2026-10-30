package com.alex.unijourneybackend.modules.user.domain.valueobject;

import java.time.LocalDate;
import java.time.ZoneId;

public record AccountState(boolean enabled, boolean locked, LocalDate credentialsExpirationDate) {

    public static AccountState active() { return new AccountState(true, false, null); }
    public AccountState lock() { return new AccountState(enabled, true, credentialsExpirationDate); }
    public AccountState unlock() { return new AccountState(enabled, false, credentialsExpirationDate); }
    public AccountState disable() { return new AccountState(false, locked, credentialsExpirationDate); }
    public AccountState withExpiration(LocalDate date) { return new AccountState(enabled, locked, date); }
    public boolean isEnabled() { return enabled; }
    public boolean isLocked() { return locked; }
    public boolean credentialsValid() {
        return credentialsExpirationDate == null
            || LocalDate.now(ZoneId.systemDefault()).isBefore(credentialsExpirationDate);
    }


}
