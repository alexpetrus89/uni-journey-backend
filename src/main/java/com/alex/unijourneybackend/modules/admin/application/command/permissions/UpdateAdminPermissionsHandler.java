package com.alex.unijourneybackend.modules.admin.application.command.permissions;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.admin.application.mapper.AdminMapper;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;

/** Replaces an admin's panels; the super admin's are not changeable (403 SUPER_ADMIN_PROTECTED). */
@Service
public class UpdateAdminPermissionsHandler implements CommandHandler<UpdateAdminPermissionsCommand, AdminView> {

    private final AdminRepositoryPort port;
    private final AdminMapper mapper;
    private final AccountDirectory accounts;

    public UpdateAdminPermissionsHandler(AdminRepositoryPort port, AdminMapper mapper, AccountDirectory accounts) {
        this.port = port;
        this.mapper = mapper;
        this.accounts = accounts;
    }

    @Override
    @Transactional
    public AdminView handle(UpdateAdminPermissionsCommand command) {
        Admin admin = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Admin with id '%s' not found.".formatted(command.id())));
        admin.changePermissions(command.permissions());
        Admin saved = port.updatePermissions(admin);
        return mapper.toResponse(saved, accounts.requireById(saved.getId()));
    }
}
