package com.alex.unijourneybackend.modules.password.application.port.out;

import java.util.List;
import java.util.Optional;

import org.springframework.lang.NonNull;

import com.alex.unijourneybackend.modules.password.domain.model.PasswordResetToken;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;


public interface PasswordResetTokenRepositoryPort {

    /**
     * Find password reset token by token value
     * @param token
     * @return Optional<PasswordResetToken>
     */
    @NonNull
    Optional<PasswordResetToken> findByToken(@NonNull String token);

    /**
     * Find all password reset tokens by userId and used false
     * @param userId
     * @return List<PasswordResetToken>
     */
    @NonNull
    List<PasswordResetToken> findAllByUserIdAndUsedFalse(@NonNull UserId userId);

    /**
     * Save password reset token
     * @param token
     */
    void save(@NonNull PasswordResetToken token);


}
