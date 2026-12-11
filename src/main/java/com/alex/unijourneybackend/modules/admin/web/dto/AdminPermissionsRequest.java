package com.alex.unijourneybackend.modules.admin.web.dto;

import java.util.Set;

import com.alex.unijourneybackend.modules.admin.domain.model.AdminPermission;

import jakarta.validation.constraints.NotNull;

/** {@code PUT /api/v1/admins/{id}/permissions}: every panel the admin may use (an empty list: none). */
public record AdminPermissionsRequest(@NotNull(message = "permissions are required") Set<AdminPermission> permissions) {}
