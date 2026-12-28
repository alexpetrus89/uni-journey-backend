package com.alex.unijourneybackend.modules.professor.application.port.out;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;


import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;


public interface ProfessorRepositoryPort {

    /**
     * Retrieves a page of professors.
     * @param query The pagination information.
     * @return A page of professors.
     */
    PageResult<Professor> findAll(PageQuery query);

    /**
     * Retrieves a professor by their ID.
     * @param id The professor ID.
     * @return The professor.
     */
    Optional<Professor> findById(UserId id);

    /**
     * Retrieves a professor by their professor code.
     * @param code The professor code.
     * @return The professor.
     */
    Optional<Professor> findByProfessorCode(ProfessorCode code);

    /**
     * Retrieves several professors with one query.
     * @param codes The professor codes.
     * @return The professors found, by code (missing codes are simply absent from the map).
     */
    Map<ProfessorCode, Professor> findAllByProfessorCodes(Collection<ProfessorCode> codes);

    /**
     * Retrieves the professor profile of the account with this username (the authenticated principal name).
     */
    Optional<Professor> findByUsername(String username);

    /**
     * Creates a new professor.
     * @param admin The professor to create.
     * @return The created professor.
     */
    Professor create(Professor professor);

    /**
     * Removes a professor profile (soft delete: the code stays referenced by courses and appeals).
     * @param professor The profile to remove.
     */
    void delete(Professor professor);

    /**
     * Checks if professor with the given professor code exists.
     * @param code The professor code to check.
     * @return true if a professor with the given professor code exists, false otherwise.
    */
    boolean existsByProfessorCode(ProfessorCode code);

    /**
     * Revives the removed professor profile of an account, if there is one (soft-deleted row).
     * @return true if a removed profile was restored: {@link #findById} returns it from now on
     */
    boolean restoreRemoved(UserId id);



}

