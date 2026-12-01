package com.alex.unijourneybackend.modules.admin.infrastructure.persistence;

import java.util.Objects;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserUniqueConstraints;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;
import java.util.NoSuchElementException;


@Repository
@Transactional(readOnly = true)
public class AdminPersistenceAdapter implements AdminRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching admins.";
    private static final String CODE_ERROR = "Database error while generating admin code";

    private final AdminJpaRepository repository;
    private final AdminTypeMapper mapper;

    public AdminPersistenceAdapter(AdminJpaRepository repository, AdminTypeMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @SuppressWarnings("null")
    public PageResult<Admin> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<AdminJpaEntity> page = repository.findAll(PageRequest.of(query.page(), query.size()));
            return new PageResult<>(
                page.getContent().stream().map(mapper::toDomain).toList(),
                page.getTotalElements());
        });
    }

    @Override
    @SuppressWarnings("null")
    public Optional<Admin> findById(UserId id) {
        return DataAccessGuard.call(
            "Database error while fetching admin by id '%s'.".formatted(id),
            () -> repository.findById(UserIdEmbeddable.of(id.id())).map(mapper::toDomain)
        );
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public Admin create(Admin admin) {
        return DataAccessGuard.call(
            "Database error while registering admin '%s'".formatted(admin.getUsername()),
            () -> {
                repository.saveAndFlush(toEntity(admin));
                return admin; // stessa istanza: gli eventi di dominio restano disponibili
            },
            UserUniqueConstraints.translatorFor(admin));
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public void delete(Admin admin) {
        DataAccessGuard.run(
            "Database error while deleting admin with id '%s'.".formatted(admin.getId()),
            () -> repository
                .findById(Objects.requireNonNull(UserIdEmbeddable.of(admin.getId().id())))
                .ifPresent(repository::delete));
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public void softDelete(Admin admin) {
        DataAccessGuard.run(
            "Database error while soft-deleting admin with id '%s'.".formatted(admin.getId()),
            () -> {
                AdminJpaEntity entity = repository
                    .findById(Objects.requireNonNull(UserIdEmbeddable.of(admin.getId().id())))
                    .orElseThrow(() -> new NoSuchElementException("Admin with id '%s' not found.".formatted(admin.getId())));
                admin.markDeleted();
                mapper.copyInto(admin, entity);
                repository.saveAndFlush(entity);
            });
    }

    @Override
    @SuppressWarnings("null")
    public boolean existsByAdminCode(AdminCode code) {
        return DataAccessGuard.call(CODE_ERROR, () -> repository.existsByAdminCode_Value(code.value()));
    }

    private AdminJpaEntity toEntity(Admin admin) {
        AdminJpaEntity entity = repository
            .findById(Objects.requireNonNull(UserIdEmbeddable.of(admin.getId().id())))
            .orElseGet(mapper::newEntity);
        mapper.copyInto(admin, entity);
        return entity;
    }


}