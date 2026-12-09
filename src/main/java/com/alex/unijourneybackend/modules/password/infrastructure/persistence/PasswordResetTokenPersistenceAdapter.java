package com.alex.unijourneybackend.modules.password.infrastructure.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.password.application.port.out.PasswordResetTokenRepositoryPort;
import com.alex.unijourneybackend.modules.password.domain.model.PasswordResetToken;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Repository
@Transactional(readOnly = true)
public class PasswordResetTokenPersistenceAdapter implements PasswordResetTokenRepositoryPort {

    private static final String FIND_ERROR = "Database error while reading password reset tokens.";
    private static final String SAVE_ERROR = "Database error while saving password reset token.";

    private final PasswordResetTokenJpaRepository repository;
    private final PasswordResetTokenPersistenceMapper mapper;

    public PasswordResetTokenPersistenceAdapter(
        PasswordResetTokenJpaRepository repository,
        PasswordResetTokenPersistenceMapper mapper
    ) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<PasswordResetToken> findByTokenHash(String tokenHash) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByTokenHash(tokenHash).map(mapper::toDomain));
    }

    @Override
    public List<PasswordResetToken> findAllByUserIdAndUsedFalse(UserId userId) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findAllByUserIdAndUsedFalse(userId.id()).stream().map(mapper::toDomain).toList());
    }

    @Override
    @Transactional
    public void save(PasswordResetToken token) {
        DataAccessGuard.run(
            SAVE_ERROR, () -> {
                PasswordResetTokenJpaEntity entity = repository
                    .findByTokenHash(token.tokenHash())
                    .orElseGet(PasswordResetTokenJpaEntity::new);
                mapper.copyInto(token, entity);
                repository.saveAndFlush(entity);   // flush here: a version conflict (token used twice) becomes a 409 inside DataAccessGuard
            }
        );
    }
}