package com.alex.unijourneybackend.modules.user.application.port.out;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PersonalId;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
public interface UserRepositoryPort {

    /**
     * Retrieves a page of users.
     * @param query The pagination information.
     * @return A page of users.
     */
    PageResult<User> findAll(PageQuery query);

    /**
     * Retrieves a page of users with a role.
     * @param role the users role
     * @param query The pagination information.
     * @return A page of users.
     */
    PageResult<User> findAllByRole(RoleType role, PageQuery query);

    /**
     * find user by his id
     * @param id
     * @return
     */
    Optional<User> findById(UserId id);

    /** The active users among {@code ids} (missing or deleted ones are skipped). */
    List<User> findAllById(Collection<UserId> ids);


    /**
     * find user by his username
     * @param username
     * @return
     */
    Optional<User> findByUsername(String username);

    /**
     * create new user
     * @param user
     * @return user
     */
    User create(User user);

    /** Persiste lo stato di un utente già esistente (o nuovo). Gli eventi restano sull'istanza passata. */
    void save(User user);

    /** Ids of the active accounts in a sign-in pause now, most recent failed sign-in first. */
    List<UserId> findLockedIds();

    /**
     * Check if a user with the given username exists
     * @param username
     * @return
     */
    boolean existsByUsername(String username);

    /**
     * Check if a user with the given tax code exists
     * @param personalId
     * @return
     */
    boolean existsByPersonalId(PersonalId personalId);

    Optional<User> findByPersonalId(PersonalId personalId);


    /**
     * Atomically counts a failed login for {@code username} and sets the end of the pause it starts,
     * if any. Safe under concurrent requests: it never loads and re-saves the User aggregate, so
     * it cannot lose increments or hit optimistic-lock conflicts. Nothing is counted during a pause.
     *
     * @param pause end of the pause started by the given number of failures in a row at the given
     *     time; null for none
     * @return empty if no user has that username, or if the account is in a pause
     */
    Optional<FailedLoginOutcome> recordFailedLogin(String username, Instant at, PauseRule pause);

    /** See {@link com.alex.unijourneybackend.modules.user.domain.model.SignInPause#endOf}. */
    @FunctionalInterface
    interface PauseRule {
        Instant endOf(int failures, Instant at);
    }

    /** Atomically resets the failed-login counter of {@code username} and its pause (no-op if already zero). */
    void resetFailedLogins(String username);
}
