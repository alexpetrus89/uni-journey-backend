package com.alex.unijourneybackend.modules.user.application.api;

import java.time.Instant;
import java.time.LocalDate;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Sign-in state of an account, for administrators.
 *
 * @param locked true after {@link User#MAX_FAILED_LOGIN_ATTEMPTS} wrong passwords in a row, until
 *               an administrator unlocks it or the holder resets the password
 * @param passwordExpiresOn null if the password never expires
 */
public record AccountSecurity(
    UserId id,
    boolean locked,
    boolean enabled,
    int failedLoginAttempts,
    Instant lastFailedLogin,
    LocalDate passwordExpiresOn
) {

    public static AccountSecurity of(User user) {
        return new AccountSecurity(user.getId(), user.isLocked(), user.isActive(), user.getFailedLoginAttempts(),
            user.getLastFailedLogin(), user.getPasswordExpiresOn());
    }

    public boolean passwordExpired(LocalDate today) {
        return passwordExpiresOn != null && !today.isBefore(passwordExpiresOn);
    }
}
