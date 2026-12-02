package com.alex.unijourneybackend.modules.professor.application.command.delete;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractDeletionApplicationService;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResultFactory;

@Service
public class DeleteProfessorHandler
    extends AbstractDeletionApplicationService
    implements CommandHandler<DeleteProfessorCommand, DeletionResult> {

    private final ProfessorRepositoryPort port;

    public DeleteProfessorHandler(
        ProfessorRepositoryPort port,
        PendingDomainEventsPublisher publisher,
        DeletionResultFactory factory
    ) {
        super(publisher, factory);
        this.port = port;
    }

    @Override
    @Transactional
    public DeletionResult handle(DeleteProfessorCommand command) {
        Professor professor = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Professor with id '%s' not found.".formatted(command.id())));

        port.delete(Objects.requireNonNull(professor, "Professor must not be null"));
        publishPendingDomainEvents(professor);
        return buildDeletionResponse(professor, professor.getProfessorCode().value());
    }


}

