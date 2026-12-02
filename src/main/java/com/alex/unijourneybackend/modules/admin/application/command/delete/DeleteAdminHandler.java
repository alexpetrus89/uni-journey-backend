package com.alex.unijourneybackend.modules.admin.application.command.delete;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractDeletionApplicationService;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResultFactory;


@Service
public class DeleteAdminHandler
    extends AbstractDeletionApplicationService
    implements CommandHandler<DeleteAdminCommand, DeletionResult> {

    private final AdminRepositoryPort port;

    public DeleteAdminHandler(
        AdminRepositoryPort port,
        PendingDomainEventsPublisher publisher,
        DeletionResultFactory factory
    ) {
        super(publisher, factory);
        this.port = port;
    }

    @Override
    @Transactional
    public DeletionResult handle(DeleteAdminCommand command) {
        Admin admin = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Admin with id '%s' not found.".formatted(command.id())));

        port.delete(Objects.requireNonNull(admin, "Admin must not be null"));

        publishPendingDomainEvents(admin);
        return buildDeletionResponse(admin, admin.getAdminCode().value());
    }


}
