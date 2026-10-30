package com.alex.unijourneybackend.modules.examination_outcome.application.command.resolve;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.examination_outcome.application.assembler.ExaminationOutcomeAssembler;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.application.support.AbstractExaminationOutcomeApplicationService;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.ExaminationOutcomeDto;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;


@Service
public class ResolveOutcomeHandler
    extends AbstractExaminationOutcomeApplicationService
    implements CommandHandler<ResolveOutcomeCommand, ExaminationOutcomeDto> {

    private final ExaminationOutcomeRepositoryPort port;
    private final StudentRepositoryPort studentPort;
    private final ExaminationOutcomeAssembler assembler;

    public ResolveOutcomeHandler(
        ExaminationOutcomeRepositoryPort port,
        StudentRepositoryPort studentPort,
        ExaminationOutcomeAssembler assembler,
        DomainEventPublisher publisher
    ) {
        super(publisher);
        this.port = port;
        this.studentPort = studentPort;
        this.assembler = assembler;
    }

    @Override
    @Transactional
    public ExaminationOutcomeDto handle(ResolveOutcomeCommand command) {
        Objects.requireNonNull(command.id(), "id must not be null");

        Student student = studentPort
            .findByUsername(Objects.requireNonNull(command.username(), "Username must not be null"))
            .orElseThrow(() -> new IllegalArgumentException("Student not found"));

        ExaminationOutcome outcome = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Examination outcome with id '%s' not found.".formatted(command.id())));

        outcome.assertOwnedBy(student.getRegister());
        outcome.resolve(command.message());

        ExaminationOutcomeDto dto = assembler.assemble(port.save(outcome));
        publishOutcomeResolvedEvent(student, dto.getAppeal().getCourse(), dto.getMessage());
        return dto;
    }


}
