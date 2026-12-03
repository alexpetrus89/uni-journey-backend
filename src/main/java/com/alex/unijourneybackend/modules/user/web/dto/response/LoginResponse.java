package com.alex.unijourneybackend.modules.user.web.dto.response;

import java.util.List;

/**
 * Body of {@code /api/v1/auth/me}, {@code /auth/login} and {@code /auth/active-role}.
 *
 * @param roles all the roles of the account ({@code ROLE_ADMIN}, {@code ROLE_PROFESSOR}, {@code ROLE_STUDENT}, in this order)
 * @param activeRole the role the session acts with, null if none is selected yet
 */
public record LoginResponse(
    String username,
    List<String> roles,
    String activeRole,
    String message
) {}
