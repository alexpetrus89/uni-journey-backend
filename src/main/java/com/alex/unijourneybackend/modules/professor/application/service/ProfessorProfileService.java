package com.alex.unijourneybackend.modules.professor.application.service;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.common.domain.exception.ProfileExistsException;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorProfileSummary;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorProfiles;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRemovalPort;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorCodeGenerator;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement.RoleRevocation;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Lifecycle of the professor profile of an account. Runs in the caller's transaction: the profile
 * and the account's PROFESSOR role change together.
 */
@Service
public class ProfessorProfileService implements ProfessorProfiles {

    private static final int MAX_PROFESSOR_CODE_GENERATION_ATTEMPTS = 5;

    private final ProfessorRepositoryPort port;
    private final ProfessorCodeGenerator generator;
    private final AccountManagement accounts;
    private final ProfessorRemovalPort removal;

    public ProfessorProfileService(
        ProfessorRepositoryPort port,
        ProfessorCodeGenerator generator,
        AccountManagement accounts,
        ProfessorRemovalPort removal
    ) {
        this.port = port;
        this.generator = generator;
        this.accounts = accounts;
        this.removal = removal;
    }

    @Override
    @Transactional
    public User addProfile(UserId accountId) {
        requireNoProfile(accountId);
        User account = accounts.grantRole(accountId, RoleType.PROFESSOR);
        createProfile(accountId);
        return account;
    }

    /** 409 PROFILE_EXISTS if the account already has a professor profile. */
    public void requireNoProfile(UserId accountId) {
        if (port.findById(Objects.requireNonNull(accountId, "accountId must not be null")).isPresent())
            throw new ProfileExistsException(RoleType.PROFESSOR.name());
    }

    /**
     * Creates the professor profile of {@code accountId} (whose PROFESSOR role is already granted).
     * A profile removed earlier is revived with its professor code.
     */
    @Transactional
    public Professor createProfile(UserId accountId) {
        if (port.restoreRemoved(accountId))
            return port.findById(accountId)
                .orElseThrow(() -> new IllegalStateException("Restored professor profile not found: " + accountId));
        return port.create(new Professor(accountId, generateUniqueProfessorCode()));
    }

    @Override
    @Transactional
    public User removeProfile(UserId accountId) {
        Professor professor = require(accountId);
        User account = accounts.revokeRole(accountId, RoleType.PROFESSOR);   // LAST_PROFILE
        port.delete(professor);
        removal.professorRemoved(accountId);
        return account;
    }

    /** Removes the professor profile; if it was the last profile, the account is deleted too. */
    @Transactional
    public RoleRevocation removeProfileOrCloseAccount(UserId accountId) {
        Professor professor = require(accountId);
        RoleRevocation revocation = accounts.revokeRoleOrClose(accountId, RoleType.PROFESSOR);
        port.delete(professor);
        removal.professorRemoved(accountId);
        return revocation;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProfessorProfileSummary> findProfile(UserId accountId) {
        return port.findById(accountId).map(p -> new ProfessorProfileSummary(p.getProfessorCode().value()));
    }

    private Professor require(UserId accountId) {
        return port.findById(Objects.requireNonNull(accountId, "accountId must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Professor with id '%s' not found.".formatted(accountId)));
    }

    private ProfessorCode generateUniqueProfessorCode() {
        for (int attempt = 0; attempt < MAX_PROFESSOR_CODE_GENERATION_ATTEMPTS; attempt++) {
            ProfessorCode candidate = generator.generate();
            Objects.requireNonNull(candidate, "Generated professor code cannot be null");
            if (!port.existsByProfessorCode(candidate)) return candidate;
        }
        throw new DataAccessServiceException("Unable to generate a unique professor code after multiple attempts.");
    }


}
