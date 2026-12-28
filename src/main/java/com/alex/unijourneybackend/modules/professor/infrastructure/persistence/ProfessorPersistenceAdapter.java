package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Repository
@Transactional(readOnly = true)
public class ProfessorPersistenceAdapter implements ProfessorRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching professors.";

    private final ProfessorJpaRepository repository;
    private final ProfessorTypeMapper mapper;
    private final AccountDirectory accounts;

    @PersistenceContext
    private EntityManager entityManager;

    public ProfessorPersistenceAdapter(ProfessorJpaRepository repository, ProfessorTypeMapper mapper, AccountDirectory accounts) {
        this.repository = repository;
        this.mapper = mapper;
        this.accounts = accounts;
    }

    @Override
    public PageResult<Professor> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<ProfessorJpaEntity> page = repository.findAll(PageRequest.of(query.page(), query.size()));
            return new PageResult<>(
                page.getContent().stream().map(mapper::toDomain).toList(),
                page.getTotalElements());
        });
    }

    @Override
    public Optional<Professor> findById(UserId id) {
        return DataAccessGuard.call(
            "Database error while fetching professor by id '%s'.".formatted(id),
            () -> repository.findById(id.id()).map(mapper::toDomain));
    }

    @Override
    public Optional<Professor> findByProfessorCode(ProfessorCode code) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByProfessorCode_Value(code.value()).map(mapper::toDomain));
    }

    @Override
    public Map<ProfessorCode, Professor> findAllByProfessorCodes(Collection<ProfessorCode> codes) {
        if (codes.isEmpty()) return Map.of();
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findByProfessorCode_ValueIn(codes.stream().map(ProfessorCode::value).distinct().toList())
            .stream()
            .map(mapper::toDomain)
            .collect(Collectors.toMap(Professor::getProfessorCode, professor -> professor)));
    }

    /** The username belongs to the account (user module): resolved to the account id first. */
    @Override
    public Optional<Professor> findByUsername(String username) {
        return accounts.findByUsername(username).flatMap(account -> findById(account.id()));
    }


    @Override
    @Transactional
    public Professor create(Professor professor) {
        return DataAccessGuard.call(
            "Database error while creating the professor profile of '%s'.".formatted(professor.getId()),
            () -> {
                ProfessorJpaEntity entity = mapper.newEntity();
                mapper.copyInto(professor, entity);
                entityManager.persist(entity);   // id assigned (the account's): persist, not merge
                entityManager.flush();
                return professor;
            });
    }

    @Override
    @Transactional
    public void delete(Professor professor) {
        DataAccessGuard.run(
            "Database error while deleting professor with id '%s'.".formatted(professor.getId()),
            () -> repository.findById(professor.getId().id()).ifPresent(entity -> {
                    entity.markDeleted();
                    repository.saveAndFlush(entity);
                }));
    }

    @Override
    public boolean existsByProfessorCode(ProfessorCode code) {
        return DataAccessGuard.call("Database error while generating professor code",
            () -> repository.existsByProfessorCodeIncludingRemoved(code.value()));
    }

    @Override
    @Transactional
    public boolean restoreRemoved(UserId id) {
        return DataAccessGuard.call("Database error while restoring the professor profile '%s'.".formatted(id),
            () -> repository.restoreRemoved(id.id()) > 0);
    }
}
