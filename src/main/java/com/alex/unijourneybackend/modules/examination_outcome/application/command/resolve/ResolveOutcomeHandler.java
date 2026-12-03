package com.alex.unijourneybackend.modules.examination_outcome.application.command.resolve;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.OutcomeView;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.OutcomeViewAssembler;
import com.alex.unijourneybackend.modules.examination_outcome.application.support.AbstractExaminationOutcomeApplicationService;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;


@Service
public class ResolveOutcomeHandler
    extends AbstractExaminationOutcomeApplicationService
    implements CommandHandler<ResolveOutcomeCommand, OutcomeView> {

    private final ExaminationOutcomeRepositoryPort port;
    private final StudentRepositoryPort studentPort;
    private final OutcomeViewAssembler assembler;

    public ResolveOutcomeHandler(
        ExaminationOutcomeRepositoryPort port,
        StudentRepositoryPort studentPort,
        OutcomeViewAssembler assembler,
        DomainEventPublisher publisher
    ) {
        super(publisher);
        this.port = port;
        this.studentPort = studentPort;
        this.assembler = assembler;
    }

    @Override
    @Transactional
    public OutcomeView handle(ResolveOutcomeCommand command) {
        Objects.requireNonNull(command.id(), "id must not be null");

        Student student = studentPort
            .findByUsername(Objects.requireNonNull(command.username(), "Username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student not found"));

        ExaminationOutcome outcome = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Examination outcome with id '%s' not found.".formatted(command.id())));

        outcome.assertOwnedBy(student.getRegister());
        outcome.resolve(command.message());

        OutcomeView view = assembler.assemble(port.save(outcome));
        publishOutcomeResolvedEvent(command.username(), student, view.appeal().course(), view.message());
        return view;
    }


}
