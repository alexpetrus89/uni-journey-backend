package com.alex.unijourneybackend.modules.student.application.command.delete;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractDeletionApplicationService;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResultFactory;

@Service
public class DeleteStudentHandler
    extends AbstractDeletionApplicationService
    implements CommandHandler<DeleteStudentCommand, DeletionResult>{

    private final StudentRepositoryPort port;

    public DeleteStudentHandler(
        StudentRepositoryPort port,
        PendingDomainEventsPublisher publisher,
        DeletionResultFactory factory
    ) {
        super(publisher, factory);
        this.port = port;
    }

    @Override
    @Transactional
    public DeletionResult handle(DeleteStudentCommand command) {
        Student student = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student with id '%s' not found.".formatted(command.id())));

        port.delete(Objects.requireNonNull(student, "Student must not be null"));
        publishPendingDomainEvents(student);
        return buildDeletionResponse(student, student.getRegister().value());
    }


}