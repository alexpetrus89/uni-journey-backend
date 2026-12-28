package com.alex.unijourneybackend.modules.user.application.api;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Account side of the profile lifecycle, called by the profile modules inside their own
 * transaction: a role is granted together with the creation of the profile and revoked together
 * with its removal. The returned {@link User} carries the domain events to publish.
 */
public interface AccountManagement {

    /**
     * Creates an account whose first profile has {@code role} (password encoded and checked by the
     * policy). Without a password the holder is sent a link to choose it.
     */
    User open(NewAccount account, RoleType role);

    /** Adds {@code role}: 409 PROFILE_EXISTS if the account already has it. */
    User grantRole(UserId id, RoleType role);

    /** Removes {@code role}: 409 LAST_PROFILE if it is the only one. */
    User revokeRole(UserId id, RoleType role);

    /** The holder changes address and phone (identity data and profile codes never change here). */
    User updateContactDetails(UserId id, Address address, PhoneNumber phone);

    /** Lifts the lock and clears the failed sign-ins. */
    User unlock(UserId id);

    /**
     * An administrator starts a password reset: the current password stops working, the sessions
     * end, and the holder is sent a link to choose the next one, which no administrator ever
     * knows. The returned user carries a PasswordResetRequiredEvent: the caller publishes it.
     */
    User requirePasswordReset(UserId id);

    /** Removes {@code role}; if it was the last one the account is soft deleted instead. */
    RoleRevocation revokeRoleOrClose(UserId id, RoleType role);

    /** Outcome of {@link #revokeRoleOrClose}. */
    record RoleRevocation(User account, boolean closed) {}
}
