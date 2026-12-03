package com.alex.unijourneybackend.modules.student.application.command.delete;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.service.StudentProfileService;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement.RoleRevocation;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractDeletionApplicationService;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResultFactory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/**
 * {@code DELETE /api/v1/students/{id}}: removes the student profile; if it was the last profile of
 * the account, the account is soft deleted too (the behaviour of single-role accounts).
 */
@Service
public class DeleteStudentHandler
    extends AbstractDeletionApplicationService
    implements CommandHandler<DeleteStudentCommand, DeletionResult>{

    private final StudentRepositoryPort port;
    private final StudentProfileService profiles;

    public DeleteStudentHandler(
        StudentRepositoryPort port,
        StudentProfileService profiles,
        PendingDomainEventsPublisher publisher,
        DeletionResultFactory factory
    ) {
        super(publisher, factory);
        this.port = port;
        this.profiles = profiles;
    }

    @Override
    @Transactional
    public DeletionResult handle(DeleteStudentCommand command) {
        Student student = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student with id '%s' not found.".formatted(command.id())));

        RoleRevocation revocation = profiles.removeProfileOrCloseAccount(student.getId());
        publishPendingDomainEvents(revocation.account());
        return buildDeletionResponse(revocation.account(), RoleType.STUDENT, student.getRegister().value());
    }


}
