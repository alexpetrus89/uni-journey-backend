package com.alex.unijourneybackend.modules.auth.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of {@code PUT /api/v1/auth/active-role}: {@code {"role": "ROLE_STUDENT"}}. */
public record ActiveRoleRequest(
    @NotBlank(message = "role is required")
    String role
) {}
