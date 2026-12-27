package com.alex.unijourneybackend.modules.user.web.dto.response;

import java.util.List;

/**
 * Body of {@code /api/v1/auth/me}, {@code /auth/login} and {@code /auth/active-role}.
 *
 * @param roles all the roles of the account ({@code ROLE_ADMIN}, {@code ROLE_PROFESSOR}, {@code ROLE_STUDENT}, in this order)
 * @param activeRole the role the session acts with, null if none is selected yet
 * @param secondFactor what the ADMIN role needs in this session: {@code NOT_NEEDED} (no such role),
 *                     {@code SETUP_REQUIRED} (no second factor enrolled), {@code REQUIRED}, {@code PROVED}
 */
public record LoginResponse(
    String username,
    List<String> roles,
    String activeRole,
    String secondFactor,
    String message
) {}
