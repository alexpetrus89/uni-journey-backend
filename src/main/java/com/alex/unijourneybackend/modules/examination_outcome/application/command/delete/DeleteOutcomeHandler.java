package com.alex.unijourneybackend.modules.examination_outcome.application.command.delete;


import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.application.support.AbstractExaminationOutcomeApplicationService;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;


/**
 * Removes an outcome. Used both to confirm an insufficient/absent/failed
 * result and to refuse a passing grade: in both cases the outcome simply
 * stops existing and the appeal is no longer pending for the student.
 */
@Service
public class DeleteOutcomeHandler
    extends AbstractExaminationOutcomeApplicationService
    implements CommandHandler<DeleteOutcomeCommand, Void> {

    private final ExaminationOutcomeRepositoryPort port;
    private final StudentRepositoryPort studentPort;

    public DeleteOutcomeHandler(
        ExaminationOutcomeRepositoryPort port,
        StudentRepositoryPort studentPort,
        DomainEventPublisher publisher
    ) {
        super(publisher);
        this.port = port;
        this.studentPort = studentPort;
    }

    @Override
    @Transactional
    public Void handle(DeleteOutcomeCommand command) {
        Objects.requireNonNull(command.id(), "id must not be null");

        Student student = studentPort
            .findByUsername(Objects.requireNonNull(command.username(), "Username must not be null"))
            .orElseThrow(() -> new IllegalArgumentException("Student not found"));

        ExaminationOutcome outcome = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Examination outcome with id '%s' not found.".formatted(command.id())));

        if (!outcome.getRegister().equals(student.getRegister()))
            throw new AccessDeniedException("This outcome does not belong to the authenticated student");

        port.delete(outcome);
        return null;
    }


}
