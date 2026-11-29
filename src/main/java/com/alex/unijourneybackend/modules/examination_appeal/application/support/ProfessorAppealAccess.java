package com.alex.unijourneybackend.modules.examination_appeal.application.support;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;

/**
 * Risolve il docente autenticato e carica un appello verificando che sia gestito da lui.
 * Condiviso dagli handler lato professore dei moduli examination_appeal ed examination_outcome.
 */
@Component
public class ProfessorAppealAccess {

    private final ProfessorRepositoryPort professorPort;
    private final ExaminationAppealRepositoryPort appealPort;

    public ProfessorAppealAccess(ProfessorRepositoryPort professorPort, ExaminationAppealRepositoryPort appealPort) {
        this.professorPort = professorPort;
        this.appealPort = appealPort;
    }

    public Professor professor(String username) {
        return professorPort
            .findByUsername(Objects.requireNonNull(username, "username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Professor with username '%s' not found.".formatted(username)));
    }

    public ExaminationAppeal managedAppeal(Professor professor, Long appealId) {
        ExaminationAppeal appeal = appealPort
            .findById(Objects.requireNonNull(appealId, "appealId must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Examination appeal with id '%s' not found.".formatted(appealId)));
        appeal.assertManagedBy(professor.getProfessorCode());
        return appeal;
    }


}
