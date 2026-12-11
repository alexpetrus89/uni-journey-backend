package com.alex.unijourneybackend.modules.admin.infrastructure.persistence;

import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;


@Repository
@Transactional(readOnly = true)
public class AdminPersistenceAdapter implements AdminRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching admins.";
    private static final String CODE_ERROR = "Database error while generating admin code";

    private final AdminJpaRepository repository;
    private final AdminTypeMapper mapper;

    @PersistenceContext
    private EntityManager entityManager;

    public AdminPersistenceAdapter(AdminJpaRepository repository, AdminTypeMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public PageResult<Admin> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<AdminJpaEntity> page = repository.findAll(PageRequest.of(query.page(), query.size()));
            return new PageResult<>(page.getContent().stream().map(mapper::toDomain).toList(), page.getTotalElements());
        });
    }

    @Override
    public Optional<Admin> findById(UserId id) {
        return DataAccessGuard.call(
            "Database error while fetching admin by id '%s'.".formatted(id),
            () -> repository.findById(id.id()).map(mapper::toDomain)
        );
    }

    @Override
    @Transactional
    public Admin create(Admin admin) {
        return DataAccessGuard.call(
            "Database error while creating the admin profile of '%s'".formatted(admin.getId()),
            () -> {
                AdminJpaEntity entity = mapper.newEntity();
                mapper.copyInto(admin, entity);
                entityManager.persist(entity);   // id assigned (the account's): persist, not merge
                entityManager.flush();
                return admin;
            });
    }

    @Override
    @Transactional
    public Admin updatePermissions(Admin admin) {
        return DataAccessGuard.call(
            "Database error while updating the permissions of admin '%s'.".formatted(admin.getId()),
            () -> {
                AdminJpaEntity entity = repository.findById(admin.getId().id())
                    .orElseThrow(() -> new NoSuchElementException("Admin with id '%s' not found.".formatted(admin.getId())));
                mapper.copyInto(admin, entity);
                repository.saveAndFlush(entity);
                return mapper.toDomain(entity);
            });
    }

    @Override
    public Optional<UserId> findSuperAdminId() {
        return DataAccessGuard.call("Database error while looking for the super admin.",
            () -> repository.findSuperAdminId().map(UserId::new));
    }

    @Override
    @Transactional
    public void delete(Admin admin) {
        DataAccessGuard.run(
            "Database error while deleting admin with id '%s'.".formatted(admin.getId()),
            () -> repository
                .findById(admin.getId().id())
                .ifPresent(entity -> {
                    entity.markDeleted();
                    repository.saveAndFlush(entity);
                }));
    }

    @Override
    public boolean existsByAdminCode(AdminCode code) {
        return DataAccessGuard.call(CODE_ERROR, () -> repository.existsByAdminCodeIncludingRemoved(code.value()));
    }

    @Override
    @Transactional
    public boolean restoreRemoved(UserId id) {
        return DataAccessGuard.call("Database error while restoring the admin profile '%s'.".formatted(id), () -> repository.restoreRemoved(id.id()) > 0);
    }


}
