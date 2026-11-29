package com.alex.unijourneybackend.modules.examination_outcome.infrastructure.persistence;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Repository
@Transactional(readOnly = true)
public class ExaminationOutcomePersistenceAdapter implements ExaminationOutcomeRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching examination outcomes.";

    private final ExaminationOutcomeJpaRepository repository;
    private final ExaminationOutcomePersistenceMapper mapper;

    public ExaminationOutcomePersistenceAdapter(ExaminationOutcomeJpaRepository repository, ExaminationOutcomePersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @SuppressWarnings("null")
    public Optional<ExaminationOutcome> findById(Long id) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findById(id).map(mapper::toDomain));
    }

    @Override
    @SuppressWarnings("null")
    public List<ExaminationOutcome> findByRegister(Register register) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByRegister(register.value()).stream().map(mapper::toDomain).toList());
    }

    @Override
    @SuppressWarnings("null")
    public List<ExaminationOutcome> findByAppealId(Long appealId) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByAppealId(appealId).stream().map(mapper::toDomain).toList());
    }


    @Override
    @Transactional
    @SuppressWarnings("null")
    public ExaminationOutcome save(ExaminationOutcome outcome) {
        return DataAccessGuard.call("Database error while saving examination outcome.", () -> {
            ExaminationOutcomeJpaEntity entity = outcome.getId() == null
                ? mapper.newEntity()
                : repository
                    .findById(outcome.getId())
                    .orElseThrow(() -> new NoSuchElementException("Examination outcome with id '%s' not found.".formatted(outcome.getId())));
            mapper.copyInto(outcome, entity);
            return mapper.toDomain(repository.saveAndFlush(entity));
        });
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public void delete(ExaminationOutcome outcome) {
        if (outcome.getId() == null) return;
        DataAccessGuard.run("Database error while deleting examination outcome.",
            () -> repository.findById(outcome.getId()).ifPresent(repository::delete));
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public void deleteByRegister(Register register) {
        DataAccessGuard.run("Database error while deleting examination outcomes.",
            () -> repository.deleteByRegister(register.value()));
    }
}