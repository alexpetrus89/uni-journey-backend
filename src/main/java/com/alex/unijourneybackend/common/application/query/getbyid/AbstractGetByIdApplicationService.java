package com.alex.unijourneybackend.common.application.query.getbyid;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
/**
 * Generic base class for "get by id" query handlers.
 * Centralizes null-check, data-access exception translation
 * and not-found handling for a single entity lookup.
 *
 * @param <I> the identifier type
 * @param <E> the domain entity type
 * @param <R> the response DTO type
 */
public abstract class AbstractGetByIdApplicationService<I, E, R> {

    /**
     * Executes the full "get by id" flow: null-check on the id,
     * data-access exception translation, not-found handling and mapping.
     *
     * @param id the identifier to look up
     * @return the mapped response
     */
    protected R getById(I id) {
        Objects.requireNonNull(id, "id cannot be null");
        E entity = findById(id)
            .orElseThrow(() -> new NoSuchElementException(buildNotFoundMessage(id)));
        return toResponse(entity);
    }

    /**
     * Looks up the entity by id. Implementations should simply delegate
     * to the repository port, without catching exceptions themselves.
     */
    protected abstract Optional<E> findById(I id);

    /**
     * Maps the found entity to its response DTO.
     */
    protected abstract R toResponse(E entity);

    /**
     * Name of the entity, used to build default error messages
     * (e.g. "Student", "Admin", "Professor").
     */
    protected abstract String entityName();

    private String buildNotFoundMessage(I id) {
        return "%s not found with id %s".formatted(entityName(), id);
    }


}