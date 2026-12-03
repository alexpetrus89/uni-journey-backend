package com.alex.unijourneybackend.modules.professor.application.command.delete;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.application.service.ProfessorProfileService;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement.RoleRevocation;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractDeletionApplicationService;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResultFactory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/**
 * {@code DELETE /api/v1/professors/{id}}: removes the professor profile; if it was the last
 * profile of the account, the account is soft deleted too.
 */
@Service
public class DeleteProfessorHandler
    extends AbstractDeletionApplicationService
    implements CommandHandler<DeleteProfessorCommand, DeletionResult> {

    private final ProfessorRepositoryPort port;
    private final ProfessorProfileService profiles;

    public DeleteProfessorHandler(
        ProfessorRepositoryPort port,
        ProfessorProfileService profiles,
        PendingDomainEventsPublisher publisher,
        DeletionResultFactory factory
    ) {
        super(publisher, factory);
        this.port = port;
        this.profiles = profiles;
    }

    @Override
    @Transactional
    public DeletionResult handle(DeleteProfessorCommand command) {
        Professor professor = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Professor with id '%s' not found.".formatted(command.id())));

        RoleRevocation revocation = profiles.removeProfileOrCloseAccount(professor.getId());
        publishPendingDomainEvents(revocation.account());
        return buildDeletionResponse(revocation.account(), RoleType.PROFESSOR, professor.getProfessorCode().value());
    }


}
