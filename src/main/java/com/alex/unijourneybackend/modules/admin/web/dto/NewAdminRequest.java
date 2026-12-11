package com.alex.unijourneybackend.modules.admin.web.dto;

import java.util.Set;

import com.alex.unijourneybackend.modules.admin.domain.model.AdminPermission;
import com.alex.unijourneybackend.modules.user.web.dto.request.StaffAccountRequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * {@code POST /api/v1/admins} (super admin only): the new admin's account data (no password, chosen
 * from the e-mailed link) and the panels he may use.
 */
public record NewAdminRequest(
    @Valid @NotNull(message = "account is required") StaffAccountRequest account,
    Set<AdminPermission> permissions
) {}
