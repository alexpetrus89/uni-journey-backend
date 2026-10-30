package com.alex.unijourneybackend.common.application.query.getpaged;

import java.util.Objects;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;

/**
 * Generic base class for "get all (paged)" query handlers.
 * Centralizes null-check on the page query, data-access exception
 * translation and entity-to-response mapping for a paginated listing.
 *
 * @param <E> the domain entity type
 * @param <R> the response DTO type
 */
public abstract class AbstractGetPagedApplicationService<E, R> {

    /**
     * Executes the full "get paged" flow: null-check on the page query,
     * data-access exception translation and mapping of each entity
     * in the page to its response DTO.
     *
     * @param pageQuery the pagination/sorting parameters
     * @return the page of mapped responses
     */
    protected PageResult<R> getPaged(PageQuery pageQuery) {
        Objects.requireNonNull(pageQuery, "pageQuery cannot be null");
        return findAll(pageQuery).map(this::toResponse);
    }

    /**
     * Looks up a page of entities. Implementations should simply delegate
     * to the repository port, without catching exceptions themselves.
     */
    protected abstract PageResult<E> findAll(PageQuery pageQuery);

    /**
     * Maps a single found entity to its response DTO.
     */
    protected abstract R toResponse(E entity);


}