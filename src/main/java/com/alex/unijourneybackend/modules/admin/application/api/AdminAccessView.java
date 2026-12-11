package com.alex.unijourneybackend.modules.admin.application.api;

import java.util.EnumSet;
import java.util.Set;

import com.alex.unijourneybackend.modules.admin.domain.model.AdminPermission;

/**
 * An administrator's access.
 *
 * @param accountId           his account
 * @param superAdmin          every panel, plus the other admins, their permissions and the Vault UI
 * @param permissions         the panels he may use (all of them for the super admin)
 * @param superAdminAccountId the super admin's account (no other admin may act on it); null if none
 */
public record AdminAccessView(String accountId, boolean superAdmin, Set<AdminPermission> permissions, String superAdminAccountId) {

    public AdminAccessView {
        permissions = permissions == null || permissions.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(permissions));
    }

    public boolean can(AdminPermission permission) {
        return superAdmin || permissions.contains(permission);
    }
}
