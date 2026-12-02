package com.alex.unijourneybackend.common.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.Optional;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.common.domain.exception.DuplicateUsernameException;

class DataAccessGuardTest {

    private static final ConstraintViolationTranslator USERNAME_TRANSLATOR = (constraint, cause) ->
        "uq_user_username".equalsIgnoreCase(constraint)
            ? Optional.of(new DuplicateUsernameException("mario@example.com", cause))
            : Optional.empty();

    /** Come Spring avvolge l'errore di Hibernate dopo saveAndFlush su un vincolo UNIQUE. */
    private static DataIntegrityViolationException uniqueViolation(String constraintName) {
        SQLException sql = new SQLException("duplicate key value violates unique constraint \"" + constraintName + "\"", "23505");
        return new DataIntegrityViolationException("could not execute statement",
            new ConstraintViolationException("could not execute statement", sql, constraintName));
    }

    @Test
    void knownUniqueConstraintBecomesDomainException() {
        assertThatThrownBy(() -> DataAccessGuard.call("db error", () -> { throw uniqueViolation("uq_user_username"); }, USERNAME_TRANSLATOR))
            .isInstanceOf(DuplicateUsernameException.class)
            .hasCauseInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unknownConstraintStaysDataAccessServiceException() {
        assertThatThrownBy(() -> DataAccessGuard.call("db error", () -> { throw uniqueViolation("uq_student_register"); }, USERNAME_TRANSLATOR))
            .isInstanceOf(DataAccessServiceException.class)
            .hasMessage("db error");
    }

    @Test
    void nonConstraintFailureStaysDataAccessServiceException() {
        assertThatThrownBy(() -> DataAccessGuard.call("db error", () -> { throw new QueryTimeoutException("timeout"); }, USERNAME_TRANSLATOR))
            .isInstanceOf(DataAccessServiceException.class);
    }


    @Test
    void optimisticLockConflictBecomesConcurrentUpdateNotARetryableFailure() {
        ObjectOptimisticLockingFailureException conflict = new ObjectOptimisticLockingFailureException(Object.class, 1L);

        assertThatThrownBy(() -> DataAccessGuard.call("db error", () -> { throw conflict; }))
            .isInstanceOf(ConcurrentUpdateException.class)
            .isNotInstanceOf(DataAccessServiceException.class)
            .hasCause(conflict);
        assertThatThrownBy(() -> DataAccessGuard.run("db error", () -> { throw new jakarta.persistence.OptimisticLockException(); }))
            .isInstanceOf(ConcurrentUpdateException.class);
        assertThatThrownBy(() -> DataAccessGuard.call("db error", () -> { throw conflict; }, USERNAME_TRANSLATOR))
            .isInstanceOf(ConcurrentUpdateException.class);
    }
}
