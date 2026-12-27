package com.alex.unijourneybackend.modules.mfa.infrastructure.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.mfa.application.port.out.SecondFactorRepositoryPort;
import com.alex.unijourneybackend.modules.mfa.domain.model.RecoveryCode;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactor;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Repository
@Transactional(readOnly = true)
public class SecondFactorPersistenceAdapter implements SecondFactorRepositoryPort {

    private static final String FIND_ERROR = "Database error while reading a second factor.";
    private static final String SAVE_ERROR = "Database error while saving a second factor.";

    private final SecondFactorJpaRepository repository;

    public SecondFactorPersistenceAdapter(SecondFactorJpaRepository repository) { this.repository = repository; }

    @Override
    public Optional<SecondFactor> find(UserId accountId) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findById(accountId.id()).map(SecondFactorPersistenceAdapter::toDomain));
    }

    @Override
    @Transactional
    public Optional<SecondFactor> findForUpdate(UserId accountId) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findForUpdate(accountId.id()).map(SecondFactorPersistenceAdapter::toDomain));
    }

    @Override
    public boolean isEnrolled(UserId accountId) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.existsByAccountIdAndTotpSecretIsNotNull(accountId.id()));
    }

    @Override
    @Transactional
    public void save(SecondFactor factor) {
        SecondFactor.Snapshot s = factor.snapshot();
        DataAccessGuard.run(SAVE_ERROR, () -> {
            SecondFactorJpaEntity entity = repository.findById(s.accountId().id())
                .orElseGet(() -> new SecondFactorJpaEntity(s.accountId().id()));
            entity.setTotpSecret(s.totpSecret());
            entity.setTotpEnabledAt(s.totpEnabledAt());
            entity.setLastStep(s.lastStep());
            entity.setPendingSecret(s.pendingSecret());
            entity.setFailedAttempts(s.failedAttempts());
            entity.setLockedUntil(s.lockedUntil());
            List<RecoveryCodeEmbeddable> codes = s.recoveryCodes().stream()
                .map(c -> new RecoveryCodeEmbeddable(c.salt(), c.hash(), c.usedAt())).toList();
            if (!codes.equals(entity.getRecoveryCodes())) {
                entity.getRecoveryCodes().clear();
                entity.getRecoveryCodes().addAll(codes);
            }
            repository.saveAndFlush(entity);
        });
    }

    @Override
    @Transactional
    public boolean delete(UserId accountId) {
        return DataAccessGuard.call(SAVE_ERROR, () -> {
            Optional<SecondFactorJpaEntity> entity = repository.findForUpdate(accountId.id());
            entity.ifPresent(repository::delete);
            repository.flush();
            return entity.isPresent();
        });
    }

    private static SecondFactor toDomain(SecondFactorJpaEntity e) {
        return SecondFactor.restore(new SecondFactor.Snapshot(
            new UserId(e.getAccountId()),
            e.getTotpSecret(),
            e.getTotpEnabledAt(),
            e.getLastStep(),
            e.getPendingSecret(),
            e.getFailedAttempts(),
            e.getLockedUntil(),
            e.getRecoveryCodes().stream().map(c -> new RecoveryCode(c.salt(), c.codeHash(), c.usedAt())).toList()));
    }
}
