package com.alex.unijourneybackend.modules.user.application.port.out;

import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * A failed login counted on an account.
 *
 * @param failures failed logins in a row, this one included
 */
public record FailedLoginOutcome(UserId userId, String username, RoleType role, int failures) {}
