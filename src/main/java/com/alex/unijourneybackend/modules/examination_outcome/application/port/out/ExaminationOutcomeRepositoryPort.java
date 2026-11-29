package com.alex.unijourneybackend.modules.examination_outcome.application.port.out;

import java.util.List;
import java.util.Optional;

import org.springframework.lang.NonNull;

import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/**
 * Operazioni richieste dai casi d'uso lato studente (lettura/chiusura) e lato
 * professore (registrazione dei risultati di un appello).
 */
public interface ExaminationOutcomeRepositoryPort {

    /**
     * Retrieves an examination outcome by id.
     * @param id the outcome id
     * @return Optional containing the outcome if found
     */
    @NonNull Optional<ExaminationOutcome> findById(@NonNull Long id);

    /**
     * Retrieves all examination outcomes for the given student register.
     * @param register the student register
     * @return list of outcomes
     */
    @NonNull List<ExaminationOutcome> findByRegister(@NonNull Register register);

    /**
     * Retrieves all examination outcomes of the given appeal.
     * @param appealId the appeal id
     * @return list of outcomes
     */
    @NonNull List<ExaminationOutcome> findByAppealId(@NonNull Long appealId);

    /**
     * Saves an examination outcome.
     * @param outcome the outcome to save
     * @return the saved outcome
     */
    @NonNull ExaminationOutcome save(@NonNull ExaminationOutcome outcome);

    /**
     * Deletes an examination outcome.
     * @param outcome the outcome to delete
     */
    void delete(@NonNull ExaminationOutcome outcome);

    /**
     * Deletes all examination outcomes for the given student register.
     * @param register the student register
     */
    void deleteByRegister(@NonNull Register register);


}