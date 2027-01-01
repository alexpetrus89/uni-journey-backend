package com.alex.unijourneybackend.modules.user.infrastructure.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.user.application.port.out.FailedLoginOutcome;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PersonalId;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.PersonalIdEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Repository
@Transactional(readOnly = true)
public class UserPersistenceAdapter implements UserRepositoryPort {

    private static final String FIND_ERROR = "Database error while reading users.";
    private static final String SAVE_ERROR = "Database error while saving user.";
    private static final String USERNAME_CHECK_ERROR = "Database error while checking username availability.";
    private static final String TAX_CODE_CHECK_ERROR = "Database error while checking tax code availability.";

    private static final String LOGIN_COUNTER_ERROR = "Database error while updating failed logins.";

    /**
     * Row-locks the credentials (FOR UPDATE) to read the lock state before the update, so exactly
     * one concurrent request sees the unlocked -> locked transition.
     * Locks the row: concurrent failures queue here, and each one sees the pause set by the previous.
     */
    private static final String LOCK_CREDENTIALS_SQL = """
        SELECT c.user_id, u.username,
               (SELECT r.role FROM auth.user_roles r WHERE r.user_id = u.id
                ORDER BY CASE r.role WHEN 'ADMIN' THEN 0 WHEN 'PROFESSOR' THEN 1 ELSE 2 END
                LIMIT 1) AS role,
               c.failed_login_attempts
        FROM auth.credentials c
        JOIN auth.users u ON u.id = c.user_id
        WHERE u.username = :username AND u.deleted = false
          AND (c.locked_until IS NULL OR c.locked_until <= :at)
        FOR UPDATE OF c
        """;

    private static final String RECORD_FAILED_LOGIN_SQL = """
        UPDATE auth.credentials
        SET failed_login_attempts = :failures,
            last_failed_login     = :at,
            locked_until          = CAST(:until AS timestamptz)
        WHERE user_id = :userId
        """;

    private static final String RESET_FAILED_LOGINS_SQL = """
        UPDATE auth.credentials c
        SET failed_login_attempts = 0, locked_until = NULL
        FROM auth.users u
        WHERE u.id = c.user_id AND u.username = :username AND u.deleted = false AND c.failed_login_attempts <> 0
        """;

    private final UserJpaRepository repository;
    private final UserMapper mapper;

    @PersistenceContext
    private EntityManager entityManager;

    public UserPersistenceAdapter(UserJpaRepository repository, UserMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public PageResult<User> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> toPageResult(repository.findAll(toPageable(query))));
    }

    @Override
    public PageResult<User> findAllByRole(RoleType role, PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Pageable pageable = toPageable(query);
            return toPageResult(role == null
                ? repository.findAll(pageable)
                : repository.findByRole(role, pageable));
        });
    }


    @Override
    public Optional<User> findById(UserId id) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findById(UserIdEmbeddable.of(id.id())).map(this::toDomain));
    }


    @Override
    public List<UserId> findLockedIds() {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findLockedIds(Instant.now()).stream().map(UserId::new).toList());
    }

    @Override
    public List<User> findAllById(Collection<UserId> ids) {
        if (ids.isEmpty()) return List.of();
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findAllById(ids.stream().map(id -> UserIdEmbeddable.of(id.id())).toList())
            .stream().map(this::toDomain).toList());
    }


    @Override
    public Optional<User> findByUsername(String username) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findByUsername(username)
            .or(() -> uniqueIgnoringCase(username))
            .map(this::toDomain));
    }


    @Override
    @Transactional // sovrascrive il readOnly della classe
    public User create(User user) {
        return DataAccessGuard.call(SAVE_ERROR, () -> {
            repository.saveAndFlush(toEntity(user));
            return user;  // stessa istanza: gli eventi di dominio registrati restano disponibili
        }, UserUniqueConstraints.translatorFor(user));
    }


    @Override
    @Transactional
    public void save(User user) {
        DataAccessGuard.run(SAVE_ERROR, () -> repository.saveAndFlush(toEntity(user)), UserUniqueConstraints.translatorFor(user));
    }


    @Override
    @Transactional
    public Optional<FailedLoginOutcome> recordFailedLogin(String username, Instant at, PauseRule pause) {
        return DataAccessGuard.call(LOGIN_COUNTER_ERROR, () -> {
            List<?> rows = entityManager
                .createNativeQuery(LOCK_CREDENTIALS_SQL)
                .setParameter("username", username)
                .setParameter("at", at)
                .getResultList();
            if (rows.isEmpty()) return Optional.empty();
            Object[] row = (Object[]) rows.get(0);
            int failures = ((Number) row[3]).intValue() + 1;
            entityManager
                .createNativeQuery(RECORD_FAILED_LOGIN_SQL)
                .setParameter("failures", failures)
                .setParameter("at", at)
                .setParameter("until", pause.endOf(failures, at))
                .setParameter("userId", row[0])
                .executeUpdate();
            return Optional.of(new FailedLoginOutcome(
                new UserId((UUID) row[0]),
                (String) row[1],
                RoleType.valueOf((String) row[2]),
                failures));
        });
    }

    @Override
    @Transactional
    public void resetFailedLogins(String username) {
        DataAccessGuard.run(LOGIN_COUNTER_ERROR, () -> entityManager
            .createNativeQuery(RESET_FAILED_LOGINS_SQL)
            .setParameter("username", username)
            .executeUpdate());
    }

    @Override
    public boolean existsByUsername(String username) {
        return DataAccessGuard.call(USERNAME_CHECK_ERROR, () -> repository.existsByUsernameIgnoreCase(username));
    }

    @Override
    public boolean existsByPersonalId(PersonalId personalId) {
        return DataAccessGuard.call(TAX_CODE_CHECK_ERROR, () -> repository.existsByPersonalId_TaxCode(PersonalIdEmbeddable.of(personalId).taxCode()));
    }

    @Override
    public Optional<User> findByPersonalId(PersonalId personalId) {
        return DataAccessGuard.call(TAX_CODE_CHECK_ERROR, () -> repository.findByPersonalId_TaxCode(PersonalIdEmbeddable.of(personalId).taxCode()).map(this::toDomain));
    }


    // ===== helper
    private Pageable toPageable(PageQuery query) {
        return PageRequest.of(query.page(), query.size());
    }

    private PageResult<User> toPageResult(Page<UserJpaEntity> page) {
        return new PageResult<>(
            page.getContent().stream().map(this::toDomain).toList(),
            page.getTotalElements());
    }

    private UserJpaEntity toEntity(User user) {
        // entità già caricata se esiste (versione, cascade, orphan removal), altrimenti nuova
        UserJpaEntity entity = repository
            .findById(UserIdEmbeddable.of(user.getId().id()))
            .orElseGet(UserJpaEntity::new);
        mapper.copyInto(user.snapshot(), entity);
        return entity;
    }

    private User toDomain(UserJpaEntity entity) {
        return new User(mapper.toSnapshot(entity));
    }



    /**
     * New usernames are stored in lower case; older ones may have capitals. An exact match comes
     * first; otherwise the account whose username differs only in case, if there is exactly one
     * (two accounts differing only in case stay reachable by their exact username only).
     */
    private Optional<UserJpaEntity> uniqueIgnoringCase(String username) {
        List<UserJpaEntity> matches = repository.findAllByUsernameIgnoreCase(username);
        return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
    }
}
