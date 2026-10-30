package com.alex.unijourneybackend.modules.examination_outcome.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Component
public class ExaminationOutcomePersistenceMapper {

    public ExaminationOutcomeJpaEntity newEntity() { return new ExaminationOutcomeJpaEntity(); }

    public ExaminationOutcome toDomain(ExaminationOutcomeJpaEntity e) {
        return ExaminationOutcome.restore(
            e.getId(),
            e.getAppealId(),
            new Register(e.getRegister()),
            e.isPresent(),
            e.getGrade(),
            e.isWithHonors(),
            e.isGraded(),
            e.isAccepted(),
            e.getMessage()
        );
    }

    public void copyInto(ExaminationOutcome o, ExaminationOutcomeJpaEntity e) {
        // appello e matricola non cambiano dopo la creazione
        if (e.getAppealId() == null) {
            e.setAppealId(o.getAppealId());
            e.setRegister(o.getRegister().value());
        }
        e.setPresent(o.isPresent());
        e.setGrade(o.getGrade());
        e.setWithHonors(o.isWithHonors());
        e.setGraded(o.isGraded());
        e.setAccepted(o.isResolved());
        e.setMessage(o.getMessage());
    }


}