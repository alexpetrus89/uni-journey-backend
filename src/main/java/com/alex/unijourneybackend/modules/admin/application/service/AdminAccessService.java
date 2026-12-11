package com.alex.unijourneybackend.modules.admin.application.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.admin.application.api.AdminAccess;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccessView;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class AdminAccessService implements AdminAccess {

    private final AccountDirectory accounts;
    private final AdminRepositoryPort admins;

    public AdminAccessService(AccountDirectory accounts, AdminRepositoryPort admins) {
        this.accounts = accounts;
        this.admins = admins;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AdminAccessView> forUsername(String username) {
        if (username == null || username.isBlank()) return Optional.empty();
        String superAdminId = admins.findSuperAdminId().map(UserId::toString).orElse(null);
        return accounts.findByUsername(username)
            .flatMap(account -> admins.findById(account.id()))
            .map(admin -> new AdminAccessView(admin.getId().toString(), admin.isSuperAdmin(), admin.getPermissions(), superAdminId));
    }
}
