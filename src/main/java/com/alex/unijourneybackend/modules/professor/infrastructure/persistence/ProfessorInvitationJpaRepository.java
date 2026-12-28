package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface ProfessorInvitationJpaRepository extends JpaRepository<ProfessorInvitationJpaEntity, UUID> {

    Optional<ProfessorInvitationJpaEntity> findByCodeHash(String codeHash);

    /** SELECT ... FOR UPDATE: serializza i tentativi concorrenti di usare lo stesso codice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from ProfessorInvitationJpaEntity i where i.codeHash = :codeHash")
    Optional<ProfessorInvitationJpaEntity> findByCodeHashForUpdate(@Param("codeHash") String codeHash);
}
