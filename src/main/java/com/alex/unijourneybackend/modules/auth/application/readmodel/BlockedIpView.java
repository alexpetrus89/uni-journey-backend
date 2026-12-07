package com.alex.unijourneybackend.modules.auth.application.readmodel;

import java.time.Instant;

/**
 * An IP blocked by too many failed sign-ins ({@code GET /api/v1/auth/blocked-ips}).
 *
 * @param blockedUntil when the block expires on its own
 */
public record BlockedIpView(String ip, Instant blockedUntil) {}
