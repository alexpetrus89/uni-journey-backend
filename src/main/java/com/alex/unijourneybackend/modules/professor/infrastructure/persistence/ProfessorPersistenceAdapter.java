package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserUniqueConstraints;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;

@Repository
@Transactional(readOnly = true)
public class ProfessorPersistenceAdapter implements ProfessorRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching professors.";

    private final ProfessorJpaRepository repository;
    private final ProfessorTypeMapper mapper;

    public ProfessorPersistenceAdapter(ProfessorJpaRepository repository, ProfessorTypeMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @SuppressWarnings("null")
    public PageResult<Professor> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<ProfessorJpaEntity> page = repository.findAll(PageRequest.of(query.page(), query.size()));
            return new PageResult<>(
                page.getContent().stream().map(mapper::toDomain).toList(),
                page.getTotalElements());
        });
    }

    @Override
    @SuppressWarnings("null")
    public Optional<Professor> findById(UserId id) {
        return DataAccessGuard.call(
            "Database error while fetching professor by id '%s'.".formatted(id),
            () -> repository.findById(UserIdEmbeddable.of(id.id())).map(mapper::toDomain));
    }

    @Override
    @SuppressWarnings("null")
    public Optional<Professor> findByProfessorCode(ProfessorCode code) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByProfessorCode_Value(code.value()).map(mapper::toDomain));
    }

    @Override
    @SuppressWarnings("null")
    public Optional<Professor> findByUsername(String username) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByUsername(username).map(mapper::toDomain));
    }


    @Override
    @Transactional
    @SuppressWarnings("null")
    public Professor create(Professor professor) {
        return DataAccessGuard.call(
            "Database error while registering professor '%s'.".formatted(professor.getUsername()),
            () -> {
                ProfessorJpaEntity entity = repository.findById(UserIdEmbeddable.of(professor.getId().id()))
                    .orElseGet(mapper::newEntity);
                mapper.copyInto(professor, entity);
                repository.saveAndFlush(entity);
                return professor;   // stessa istanza: gli eventi registrati restano disponibili
            },
            UserUniqueConstraints.translatorFor(professor));
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public void delete(Professor professor) {
        DataAccessGuard.run(
            "Database error while deleting professor with id '%s'.".formatted(professor.getId()),
            () -> repository.findById(UserIdEmbeddable.of(professor.getId().id())).ifPresent(repository::delete));
    }

    @Override
    @SuppressWarnings("null")
    public boolean existsByProfessorCode(ProfessorCode code) {
        return DataAccessGuard.call("Database error while generating professor code",
            () -> repository.existsByProfessorCode_Value(code.value()));
    }
}