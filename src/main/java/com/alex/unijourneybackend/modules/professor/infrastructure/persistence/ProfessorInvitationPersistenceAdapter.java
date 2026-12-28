package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorInvitationRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.ProfessorInvitation;

@Repository
public class ProfessorInvitationPersistenceAdapter implements ProfessorInvitationRepositoryPort {

    private static final String FIND_ERROR = "Database error while reading professor invitations.";
    private static final String SAVE_ERROR = "Database error while saving professor invitation.";

    private final ProfessorInvitationJpaRepository repository;

    public ProfessorInvitationPersistenceAdapter(ProfessorInvitationJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProfessorInvitation> findByCodeHash(String codeHash) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByCodeHash(codeHash).map(this::toDomain));
    }

    /** MANDATORY: il lock ha senso solo dentro la transazione che poi consuma l'invito. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<ProfessorInvitation> findByCodeHashForUpdate(String codeHash) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByCodeHashForUpdate(codeHash).map(this::toDomain));
    }

    @Override
    @Transactional
    public void save(ProfessorInvitation invitation) {
        DataAccessGuard.run(SAVE_ERROR, () -> {
            ProfessorInvitationJpaEntity entity = repository.findById(invitation.id())
                .orElseGet(() -> ProfessorInvitationJpaEntity.create(
                    invitation.id(), invitation.codeHash(), invitation.email(), invitation.issuedBy(),
                    invitation.createdAt(), invitation.expiresAt()));
            entity.setUsedAt(invitation.usedAt());
            repository.saveAndFlush(entity);
        });
    }

    private ProfessorInvitation toDomain(ProfessorInvitationJpaEntity entity) {
        return ProfessorInvitation.restore(
            entity.getId(), entity.getCodeHash(), entity.getEmail(), entity.getIssuedBy(),
            entity.getCreatedAt(), entity.getExpiresAt(), entity.getUsedAt());
    }
}
