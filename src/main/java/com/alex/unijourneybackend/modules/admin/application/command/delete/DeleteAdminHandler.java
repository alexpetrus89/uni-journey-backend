package com.alex.unijourneybackend.modules.admin.application.command.delete;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.admin.application.service.AdminProfileService;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement.RoleRevocation;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractDeletionApplicationService;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResultFactory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;


/**
 * {@code DELETE /api/v1/admins/{id}}: removes the admin profile; if it was the last profile of
 * the account, the account is soft deleted too.
 */
@Service
public class DeleteAdminHandler
    extends AbstractDeletionApplicationService
    implements CommandHandler<DeleteAdminCommand, DeletionResult> {

    private final AdminRepositoryPort port;
    private final AdminProfileService profiles;

    public DeleteAdminHandler(
        AdminRepositoryPort port,
        AdminProfileService profiles,
        PendingDomainEventsPublisher publisher,
        DeletionResultFactory factory
    ) {
        super(publisher, factory);
        this.port = port;
        this.profiles = profiles;
    }

    @Override
    @Transactional
    public DeletionResult handle(DeleteAdminCommand command) {
        Admin admin = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Admin with id '%s' not found.".formatted(command.id())));

        RoleRevocation revocation = profiles.removeProfileOrCloseAccount(admin.getId());
        publishPendingDomainEvents(revocation.account());
        return buildDeletionResponse(revocation.account(), RoleType.ADMIN, admin.getAdminCode().value());
    }


}
