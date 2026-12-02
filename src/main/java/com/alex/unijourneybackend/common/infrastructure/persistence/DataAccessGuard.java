package com.alex.unijourneybackend.common.infrastructure.persistence;


import java.util.Optional;
import java.util.function.Supplier;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;

import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceException;

/**
 * Translates persistence exceptions at the adapter boundary: an optimistic-locking conflict
 * becomes {@link ConcurrentUpdateException} (409, no retry), everything else
 * {@link DataAccessServiceException} (503, retryable).
 */
public final class DataAccessGuard {

    private DataAccessGuard() {}

    public static <T> T call(String message, Supplier<T> action) {
        try {
            return action.get();
        } catch (OptimisticLockingFailureException | OptimisticLockException exception) {
            throw new ConcurrentUpdateException(exception);
        } catch (DataAccessException | PersistenceException exception) {
            throw new DataAccessServiceException(message, exception);
        }
    }


    /**
     * Come {@link #call(String, Supplier)}, ma se l'errore e' la violazione di un vincolo noto al
     * {@code translator} lancia l'eccezione di dominio corrispondente invece di
     * {@link DataAccessServiceException}. Serve a non trattare come guasto del DB (503, retry)
     * un conflitto di dati (409, nessun retry).
     */
    public static <T> T call(String message, Supplier<T> action, ConstraintViolationTranslator translator) {
        try {
            return action.get();
        } catch (OptimisticLockingFailureException | OptimisticLockException exception) {
            throw new ConcurrentUpdateException(exception);
        } catch (DataAccessException | PersistenceException exception) {
            throw violatedConstraint(exception)
                .flatMap(constraint -> translator.translate(constraint, exception))
                .orElseGet(() -> new DataAccessServiceException(message, exception));
        }
    }


    /** Nome del vincolo violato, cercato lungo la catena delle cause (Spring avvolge l'eccezione di Hibernate). */
    static Optional<String> violatedConstraint(Throwable exception) {
        for (Throwable current = exception; current != null; current = current.getCause()) {
            if (current instanceof ConstraintViolationException violation && violation.getConstraintName() != null)
                return Optional.of(violation.getConstraintName());
            if (current.getCause() == current)
                break;
        }
        return Optional.empty();
    }


    /** Variante di {@link #run(String, Runnable)} con traduzione dei vincoli, come {@link #call(String, Supplier, ConstraintViolationTranslator)}. */
    public static void run(String message, Runnable action, ConstraintViolationTranslator translator) {
        call(message, () -> {
            action.run();
            return null;
        }, translator);
    }


    public static void run(String message, Runnable action) {
        try {
            action.run();
        } catch (OptimisticLockingFailureException | OptimisticLockException exception) {
            throw new ConcurrentUpdateException(exception);
        } catch (DataAccessException | PersistenceException exception) {
            throw new DataAccessServiceException(message, exception);
        }
    }


}


