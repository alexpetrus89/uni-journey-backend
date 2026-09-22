package com.alex.unijourneybackend.common.application.support;

import java.util.function.Supplier;

import org.springframework.dao.DataAccessException;

import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;

import jakarta.persistence.PersistenceException;

/**
 * Base class for application services (query or command handlers) that need
 * uniform translation of persistence-layer exceptions into
 * {@link DataAccessServiceException}.
 *
 * Intentionally has no dependency on registration-specific concerns
 * (event publishing, response building): those belong to
 * {@code AbstractRegistrationApplicationService}, which extends this class.
 */
public abstract class AbstractDataAccessApplicationService {

    /**
     * Handles data access operations with proper exception handling.
     *
     * @param <T> the type of the result
     * @param message the error message
     * @param action the data access action
     * @return the result of the action
     */
    protected <T> T withDataAccessHandling(String message, Supplier<T> action) {
        try {
            return action.get();
        } catch (DataAccessException | PersistenceException exception) {
            throw new DataAccessServiceException(message, exception);
        }
    }

}
