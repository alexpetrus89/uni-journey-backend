package com.alex.unijourneybackend.modules.examination_outcome.application.service;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.application.api.PendingGrades;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Service
public class PendingGradesService implements PendingGrades {

    private final ExaminationOutcomeRepositoryPort outcomes;
    private final ExaminationAppealRepositoryPort appeals;

    public PendingGradesService(ExaminationOutcomeRepositoryPort outcomes, ExaminationAppealRepositoryPort appeals) {
        this.outcomes = outcomes;
        this.appeals = appeals;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existFor(Register register) {
        return outcomes.findByRegister(register).stream().anyMatch(outcome -> outcome.canBeAccepted());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existFor(Register register, Set<CourseId> courses) {
        return outcomes.findByRegister(register).stream()
            .filter(outcome -> outcome.canBeAccepted())
            .flatMap(outcome -> appeals.findById(outcome.getAppealId()).stream())
            .anyMatch(appeal -> courses.contains(appeal.getCourseId()));
    }
}
