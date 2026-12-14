package com.alex.unijourneybackend.modules.admin.domain.model;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import com.alex.unijourneybackend.common.domain.exception.SuperAdminProtectedException;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Administrator profile of an account, keyed by the account id. The person's data (names, e-mail)
 * belong to the user module: the profile references the account by id only.
 * <p>
 * One administrator is the super admin: he has every {@link AdminPermission} and what is his alone
 * (the other admins, their permissions, the Vault UI); his profile cannot be removed and his
 * permissions are not stored. Every other admin has the permissions granted to him.
 */
public class Admin {

    private final UserId id;
    private final AdminCode adminCode;
    private final boolean superAdmin;
    private final EnumSet<AdminPermission> permissions;

    /** A new administrator (never the super admin) with the panels chosen by the super admin. */
    public Admin(UserId accountId, AdminCode adminCode, Set<AdminPermission> permissions) {
        this(accountId, adminCode, false, permissions);
    }

    private Admin(UserId accountId, AdminCode adminCode, boolean superAdmin, Set<AdminPermission> permissions) {
        this.id = Objects.requireNonNull(accountId, "accountId must not be null");
        this.adminCode = Objects.requireNonNull(adminCode, "adminCode must not be null");
        this.superAdmin = superAdmin;
        this.permissions = copyOf(permissions);
    }

    public static Admin restore(UserId accountId, AdminCode adminCode, boolean superAdmin, Set<AdminPermission> permissions) {
        return new Admin(accountId, adminCode, superAdmin, permissions);
    }

    /** The id of the account this profile belongs to. */
    public UserId getId() { return id; }

    public AdminCode getAdminCode() { return adminCode; }

    public boolean isSuperAdmin() { return superAdmin; }

    /** What this admin may use: every permission for the super admin. */
    public Set<AdminPermission> getPermissions() {
        return superAdmin ? EnumSet.allOf(AdminPermission.class) : EnumSet.copyOf(permissions);
    }

    public boolean can(AdminPermission permission) {
        return superAdmin || permissions.contains(permission);
    }

    /** Replaces the panels of an ordinary admin; the super admin has them all and keeps them. */
    public void changePermissions(Set<AdminPermission> granted) {
        if (superAdmin) throw new SuperAdminProtectedException();
        permissions.clear();
        permissions.addAll(copyOf(granted));
    }

    /** The super admin's profile stays: removing it would leave nobody able to manage the admins. */
    public void assertRemovable() {
        if (superAdmin) throw new SuperAdminProtectedException();
    }

    private static EnumSet<AdminPermission> copyOf(Set<AdminPermission> permissions) {
        return permissions == null || permissions.isEmpty()
            ? EnumSet.noneOf(AdminPermission.class)
            : EnumSet.copyOf(permissions);
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Admin other && id.equals(other.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
