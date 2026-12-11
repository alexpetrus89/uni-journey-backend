package com.alex.unijourneybackend.modules.admin.application.service;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.common.domain.exception.ProfileExistsException;
import com.alex.unijourneybackend.modules.admin.application.api.AdminProfiles;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.domain.model.AdminPermission;
import com.alex.unijourneybackend.modules.admin.domain.service.AdminCodeGenerator;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement.RoleRevocation;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Lifecycle of the admin profile of an account. Runs in the caller's transaction: the profile and
 * the account's ADMIN role change together.
 */
@Service
public class AdminProfileService implements AdminProfiles {

    private static final int MAX_ADMIN_CODE_GENERATION_ATTEMPTS = 5;

    private final AdminRepositoryPort port;
    private final AdminCodeGenerator generator;
    private final AccountManagement accounts;

    public AdminProfileService(AdminRepositoryPort port, AdminCodeGenerator generator, AccountManagement accounts) {
        this.port = port;
        this.generator = generator;
        this.accounts = accounts;
    }

    @Override
    @Transactional
    public User addProfile(UserId accountId) {
        if (port.findById(Objects.requireNonNull(accountId, "accountId must not be null")).isPresent())
            throw new ProfileExistsException(RoleType.ADMIN.name());
        User account = accounts.grantRole(accountId, RoleType.ADMIN);
        createProfile(accountId, Set.of());   // no panel until the super admin grants some
        return account;
    }

    /**
     * Creates the admin profile of {@code accountId} (whose ADMIN role is already granted) with the
     * panels chosen by the super admin. A profile removed earlier is revived with its admin code,
     * and gets these panels instead of the ones it had.
     */
    @Transactional
    public Admin createProfile(UserId accountId, Set<AdminPermission> permissions) {
        if (port.restoreRemoved(accountId)) {
            Admin restored = port
                .findById(accountId)
                .orElseThrow(() -> new IllegalStateException("Restored admin profile not found: " + accountId));
            restored.changePermissions(permissions);
            return port.updatePermissions(restored);
        }
        return port.create(new Admin(accountId, generateUniqueAdminCode(), permissions));
    }

    @Override
    @Transactional
    public User removeProfile(UserId accountId) {
        Admin admin = require(accountId);
        admin.assertRemovable();   // never the super admin
        User account = accounts.revokeRole(accountId, RoleType.ADMIN);   // LAST_PROFILE
        port.delete(admin);
        return account;
    }

    /** Removes the admin profile; if it was the last profile, the account is deleted too. */
    @Transactional
    public RoleRevocation removeProfileOrCloseAccount(UserId accountId) {
        Admin admin = require(accountId);
        admin.assertRemovable();   // never the super admin
        RoleRevocation revocation = accounts.revokeRoleOrClose(accountId, RoleType.ADMIN);
        port.delete(admin);
        return revocation;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> findAdminCode(UserId accountId) {
        return port.findById(accountId).map(admin -> admin.getAdminCode().value());
    }

    private Admin require(UserId accountId) {
        return port
            .findById(Objects.requireNonNull(accountId, "accountId must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Admin with id '%s' not found.".formatted(accountId)));
    }

    private AdminCode generateUniqueAdminCode() {
        for (int attempt = 0; attempt < MAX_ADMIN_CODE_GENERATION_ATTEMPTS; attempt++) {
            AdminCode candidate = generator.generate();
            Objects.requireNonNull(candidate, "Generated admin code cannot be null");
            if (!port.existsByAdminCode(candidate)) return candidate;
        }
        throw new DataAccessServiceException("Unable to generate a unique admin code after multiple attempts.");
    }


}
