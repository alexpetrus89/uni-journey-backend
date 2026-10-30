package com.alex.unijourneybackend.modules.password.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.password.application.port.out.PasswordResetTokenRepositoryPort;
import com.alex.unijourneybackend.modules.password.domain.model.PasswordResetToken;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class PasswordResetTokenWriter {

    private final PasswordResetTokenRepositoryPort port;

    public PasswordResetTokenWriter(PasswordResetTokenRepositoryPort port) {
        this.port = port;
    }

    @Transactional
    public void save(UserId userId, String tokenValue, int expiryMinutes) {
        port.save(new PasswordResetToken(tokenValue, userId, expiryMinutes));
    }


}
