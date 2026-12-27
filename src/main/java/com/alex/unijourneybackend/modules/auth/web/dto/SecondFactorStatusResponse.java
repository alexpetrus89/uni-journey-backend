package com.alex.unijourneybackend.modules.auth.web.dto;

import java.time.Instant;

/**
 * {@code GET /api/v1/me/second-factor}.
 *
 * @param state             NOT_NEEDED, SETUP_REQUIRED, REQUIRED or PROVED, as in {@code /auth/me}
 * @param totpEnabledAt     null if no second factor is enrolled
 * @param recoveryCodesLeft codes not used yet
 */
public record SecondFactorStatusResponse(String state, Instant totpEnabledAt, int recoveryCodesLeft) {}
