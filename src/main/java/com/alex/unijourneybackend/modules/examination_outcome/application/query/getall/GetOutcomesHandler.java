package com.alex.unijourneybackend.modules.examination_outcome.application.query.getall;

import java.util.List;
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
import java.util.NoSuchElementException;

@Service
public class GetOutcomesHandler
    implements QueryHandler<GetOutcomesQuery, List<ExaminationOutcomeDto>> {

    private final ExaminationOutcomeRepositoryPort port;
    private final StudentRepositoryPort studentPort;
    private final ExaminationOutcomeAssembler assembler;

    public GetOutcomesHandler(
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
    public List<ExaminationOutcomeDto> handle(GetOutcomesQuery query) {
        Student student = studentPort
            .findByUsername(Objects.requireNonNull(query.username(), "Username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student not found"));

        List<ExaminationOutcome> pending = port
            .findByRegister(Objects.requireNonNull(student.getRegister(), "Student register must not be null"))
            .stream()
            .filter(o -> o.isGraded() && !o.isResolved())
            .toList();

        return assembler.assembleAll(pending);
    }


}
