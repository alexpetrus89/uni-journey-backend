package com.alex.unijourneybackend.modules.password.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.password.domain.model.PasswordResetToken;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Component
public class PasswordResetTokenPersistenceMapper {

    public PasswordResetToken toDomain(PasswordResetTokenJpaEntity e) {
        return PasswordResetToken.restore(e.getTokenHash(), new UserId(e.getUserId()), e.getExpiryDate(), e.isUsed());
    }

    public void copyInto(PasswordResetToken token, PasswordResetTokenJpaEntity e) {
        e.setTokenHash(token.tokenHash());
        e.setUserId(token.userId().id());
        e.setExpiryDate(token.expiryDate());
        e.setUsed(token.isUsed());
    }


}
