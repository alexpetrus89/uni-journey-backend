package com.alex.unijourneybackend.modules.examination_outcome.application.query.getbyid;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.examination_outcome.application.assembler.ExaminationOutcomeAssembler;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.ExaminationOutcomeDto;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

@Service
public class GetOutcomeByIdHandler
    implements QueryHandler<GetOutcomeByIdQuery, ExaminationOutcomeDto> {

    private final ExaminationOutcomeRepositoryPort port;
    private final StudentRepositoryPort studentPort;
    private final ExaminationOutcomeAssembler assembler;

    public GetOutcomeByIdHandler(
        ExaminationOutcomeRepositoryPort port,
        StudentRepositoryPort studentPort,
        ExaminationOutcomeAssembler assembler
    ) {
        this.port = port;
        this.studentPort = studentPort;
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public ExaminationOutcomeDto handle(GetOutcomeByIdQuery query) {
        Objects.requireNonNull(query.id(), "id must not be null");

        Student student = studentPort
            .findByUsername(Objects.requireNonNull(query.username(), "Username must not be null"))
            .orElseThrow(() -> new IllegalArgumentException("Student not found"));

        ExaminationOutcome outcome = port
            .findById(Objects.requireNonNull(query.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Examination outcome with id '%s' not found.".formatted(query.id())));

        outcome.assertOwnedBy(student.getRegister());
        return assembler.assemble(outcome);
    }


}
