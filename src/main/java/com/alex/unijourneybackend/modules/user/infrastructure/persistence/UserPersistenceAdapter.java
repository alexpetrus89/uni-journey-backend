package com.alex.unijourneybackend.modules.user.infrastructure.persistence;

import java.util.List;
import java.util.Optional;

import org.hibernate.Hibernate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;

@Repository
@Transactional(readOnly = true)
public class UserPersistenceAdapter implements UserRepositoryPort {

    private static final String FIND_ERROR = "Database error while reading users.";
    private static final String SAVE_ERROR = "Database error while saving user.";
    private static final String USERNAME_CHECK_ERROR = "Database error while checking username availability.";
    private static final String TAX_CODE_CHECK_ERROR = "Database error while checking tax code availability.";

    private final UserJpaRepository repository;
    private final List<UserTypeMapper<?, ?>> typeMappers;

    public UserPersistenceAdapter(UserJpaRepository repository, List<UserTypeMapper<?, ?>> typeMappers) {
        this.repository = repository;
        this.typeMappers = typeMappers;
    }

    @Override
    @SuppressWarnings("null")
    public PageResult<User> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> toPageResult(repository.findAll(toPageable(query))));
    }

    @Override
    @SuppressWarnings("null")
    public PageResult<User> findAllByRole(RoleType role, PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Pageable pageable = toPageable(query);
            return toPageResult(role == null
                ? repository.findAll(pageable)
                : repository.findByRole(role, pageable));
        });
    }


    @Override
    @SuppressWarnings("null")
    public Optional<User> findById(UserId id) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findById(UserIdEmbeddable.of(id.id())).map(this::toDomain));
    }


    @Override
    @SuppressWarnings("null")
    public Optional<User> findByUsername(String username) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByUsername(username).map(this::toDomain));
    }


    @Override
    @Transactional // sovrascrive il readOnly della classe
    @SuppressWarnings("null")
    public User create(User user) {
        return DataAccessGuard.call(SAVE_ERROR, () -> {
            repository.saveAndFlush(toEntity(user));
            return user;  // stessa istanza: gli eventi di dominio registrati restano disponibili
        }, UserUniqueConstraints.translatorFor(user));
    }


    @Override
    @Transactional
    @SuppressWarnings("null")
    public void save(User user) {
        DataAccessGuard.run(SAVE_ERROR, () -> repository.saveAndFlush(toEntity(user)), UserUniqueConstraints.translatorFor(user));
    }


    @Override
    @SuppressWarnings("null")
    public boolean existsByUsername(String username) {
        return DataAccessGuard.call(USERNAME_CHECK_ERROR, () -> repository.existsByUsername(username));
    }

    @Override
    @SuppressWarnings("null")
    public boolean existsByTaxCode(TaxCode taxCode) {
        return DataAccessGuard.call(TAX_CODE_CHECK_ERROR, () -> repository.existsByTaxCode(taxCode));
    }


    // ===== helper
    private Pageable toPageable(PageQuery query) {
        return PageRequest.of(query.page(), query.size());
    }

    @SuppressWarnings("null")
    private PageResult<User> toPageResult(Page<UserJpaEntity> page) {
        return new PageResult<>(
            page.getContent().stream().map(this::toDomain).toList(),
            page.getTotalElements());
    }

    @SuppressWarnings({"unchecked", "rawtypes", "null"})
    private UserJpaEntity toEntity(User user) {
        UserTypeMapper mapper = typeMappers
            .stream()
            .filter(m -> m.domainType().isInstance(user))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No mapper for " + user.getClass().getName()));

        // entità già caricata se esiste (versione, cascade, orphan removal), altrimenti nuova
        UserJpaEntity entity = repository
            .findById(UserIdEmbeddable.of(user.getId().id()))
            .orElseGet(mapper::newEntity);
        mapper.copyInto(user, entity);
        return entity;
    }

    @SuppressWarnings({"unchecked", "rawtypes", "null"})
    private User toDomain(UserJpaEntity entity) {
        UserJpaEntity real = (UserJpaEntity) Hibernate.unproxy(entity);   // evita i proxy Hibernate
        UserTypeMapper mapper = typeMappers
            .stream()
            .filter(m -> m.entityType().isInstance(real))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No mapper for " + real.getClass().getName()));
        return mapper.toDomain(real);
    }


}