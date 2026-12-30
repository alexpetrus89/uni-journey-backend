package com.alex.unijourneybackend.modules.examination_outcome.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.examination_outcome.application.api.PendingGrades;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Service
public class PendingGradesService implements PendingGrades {

    private final ExaminationOutcomeRepositoryPort outcomes;

    public PendingGradesService(ExaminationOutcomeRepositoryPort outcomes) {
        this.outcomes = outcomes;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existFor(Register register) {
        return outcomes.findByRegister(register).stream().anyMatch(outcome -> outcome.canBeAccepted());
    }
}
