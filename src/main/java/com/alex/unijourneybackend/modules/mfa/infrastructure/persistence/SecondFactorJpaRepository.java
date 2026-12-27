package com.alex.unijourneybackend.modules.mfa.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface SecondFactorJpaRepository extends JpaRepository<SecondFactorJpaEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from SecondFactorJpaEntity f where f.accountId = :accountId")
    Optional<SecondFactorJpaEntity> findForUpdate(UUID accountId);

    @Query("select count(f) > 0 from SecondFactorJpaEntity f where f.accountId = :accountId and (f.totpSecret is not null or f.passkeys is not empty)")
    boolean isEnrolled(UUID accountId);
}
