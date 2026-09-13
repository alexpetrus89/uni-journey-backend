package com.alex.unijourneybackend.modules.examination_outcome.application.query.getall;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.examination_outcome.port.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.ExaminationOutcomeDto;
import com.alex.unijourneybackend.modules.examination_outcome.web.mapper.ExaminationOutcomeMapper;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.StudentResolver;

@Service
public class GetOutcomesHandler {

    private final ExaminationOutcomeRepositoryPort port;
    private final StudentResolver studentResolver;

    public GetOutcomesHandler(ExaminationOutcomeRepositoryPort port, StudentResolver studentResolver) {
        this.port = port;
        this.studentResolver = studentResolver;
    }

    @Transactional(readOnly = true)
    public List<ExaminationOutcomeDto> handle(GetOutcomesQuery query) {
        Student student = studentResolver.resolveByUsername(query.username());

        return port
            .findByRegister(Objects.requireNonNull(student.getRegister().toString(), "Student register must not be null"))
            .stream()
            .filter(outcome -> outcome.isGraded() && !outcome.isAccepted())
            .map(ExaminationOutcomeMapper::toDto)
            .toList();
    }
}
