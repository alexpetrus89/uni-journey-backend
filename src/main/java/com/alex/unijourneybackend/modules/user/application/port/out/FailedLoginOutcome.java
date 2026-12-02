package com.alex.unijourneybackend.modules.user.application.port.out;

import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Result of an atomic failed-login update.
 *
 * @param newlyLocked true only for the request that moved the account from unlocked to locked
 */
public record FailedLoginOutcome(UserId userId, String username, RoleType role, boolean newlyLocked) {}
