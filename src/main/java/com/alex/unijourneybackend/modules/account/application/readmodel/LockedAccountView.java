package com.alex.unijourneybackend.modules.account.application.readmodel;

import java.time.Instant;
import java.util.List;

/**
 * An account in a sign-in pause, in the administrators' list ({@code GET /api/v1/accounts/locked}).
 *
 * @param lockedUntil end of the pause; null if only a password reset or an unlock ends it
 */
public record LockedAccountView(
    String id,
    String username,
    String firstName,
    String lastName,
    List<String> roles,
    int failedLoginAttempts,
    Instant lastFailedLogin,
    Instant lockedUntil,
    boolean canUnlock
) {}
