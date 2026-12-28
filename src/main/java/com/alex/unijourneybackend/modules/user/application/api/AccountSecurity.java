package com.alex.unijourneybackend.modules.user.application.api;

import java.time.Instant;
import java.time.LocalDate;

import com.alex.unijourneybackend.modules.user.domain.model.SignInPause;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Sign-in state of an account, for administrators.
 *
 * @param locked password sign-ins are paused now after wrong passwords in a row ({@link SignInPause})
 * @param lockedUntil end of the pause; null without one, or if only a reset or an administrator ends it
 * @param passwordExpiresOn null if the password never expires
 */
public record AccountSecurity(
    UserId id,
    boolean locked,
    Instant lockedUntil,
    boolean enabled,
    int failedLoginAttempts,
    Instant lastFailedLogin,
    LocalDate passwordExpiresOn
) {

    public static AccountSecurity of(User user) {
        return new AccountSecurity(user.getId(), user.isLocked(),
            SignInPause.endsByItself(user.getFailedLoginAttempts()) ? user.getLockedUntil() : null,
            user.isActive(), user.getFailedLoginAttempts(),
            user.getLastFailedLogin(), user.getPasswordExpiresOn());
    }

    public boolean passwordExpired(LocalDate today) {
        return passwordExpiresOn != null && !today.isBefore(passwordExpiresOn);
    }
}
