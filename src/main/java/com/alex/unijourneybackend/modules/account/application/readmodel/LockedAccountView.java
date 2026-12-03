package com.alex.unijourneybackend.modules.account.application.readmodel;

import java.time.Instant;
import java.util.List;

/** A locked account in the administrators' list ({@code GET /api/v1/accounts/locked}). */
public record LockedAccountView(
    String id,
    String username,
    String firstName,
    String lastName,
    List<String> roles,
    int failedLoginAttempts,
    Instant lastFailedLogin,
    boolean canUnlock
) {}
