package com.alex.unijourneybackend.modules.password.application.port.out;

import java.util.List;
import java.util.Optional;


import com.alex.unijourneybackend.modules.password.domain.model.PasswordResetToken;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;


public interface PasswordResetTokenRepositoryPort {

    /**
     * Find password reset token by token value
     * @param token
     * @return Optional<PasswordResetToken>
     */
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    /**
     * Find all password reset tokens by userId and used false
     * @param userId
     * @return List<PasswordResetToken>
     */
    List<PasswordResetToken> findAllByUserIdAndUsedFalse(UserId userId);

    /**
     * Save password reset token
     * @param token
     */
    void save(PasswordResetToken token);


}
