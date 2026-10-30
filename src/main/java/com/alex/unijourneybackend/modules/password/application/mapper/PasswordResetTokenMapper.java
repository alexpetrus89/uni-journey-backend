package com.alex.unijourneybackend.modules.password.application.mapper;


import com.alex.unijourneybackend.modules.password.domain.model.PasswordResetToken;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.password.infrastructure.persistence.PasswordResetTokenJpaEntity;
import org.springframework.stereotype.Component;
@Component
public class PasswordResetTokenMapper {

    public PasswordResetToken toDomain(PasswordResetTokenJpaEntity e) {
        return PasswordResetToken.restore(e.getToken(), new UserId(e.getUserId()), e.getExpiryDate(), e.isUsed());
    }

    public void copyInto(PasswordResetToken token, PasswordResetTokenJpaEntity e) {
        e.setToken(token.token());
        e.setUserId(token.userId().id());
        e.setExpiryDate(token.expiryDate());
        e.setUsed(token.isUsed());
    }


}