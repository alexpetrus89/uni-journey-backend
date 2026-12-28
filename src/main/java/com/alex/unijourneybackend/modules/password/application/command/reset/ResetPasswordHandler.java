package com.alex.unijourneybackend.modules.password.application.command.reset;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.application.port.out.AccountSessionsPort;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.modules.password.application.port.out.PasswordResetTokenRepositoryPort;
import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.modules.password.domain.model.PasswordResetToken;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.AccountUnlockedEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.port.PasswordEncoderPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class ResetPasswordHandler
    implements CommandHandler<ResetPasswordCommand, String> {

    private final PasswordResetTokenRepositoryPort tokenPort;
    private final UserRepositoryPort userPort;
    private final PasswordEncoderPort encoder;
    private final PasswordRuleEngine ruleEngine;
    private final PendingDomainEventsPublisher publisher;
    private final AccountSessionsPort sessions;

    public ResetPasswordHandler(
        PasswordResetTokenRepositoryPort tokenPort,
        UserRepositoryPort userPort,
        PasswordEncoderPort encoder,
        PasswordRuleEngine ruleEngine,
        PendingDomainEventsPublisher publisher,
        AccountSessionsPort sessions
    ) {
        this.tokenPort = tokenPort;
        this.userPort = userPort;
        this.encoder = encoder;
        this.ruleEngine = ruleEngine;
        this.publisher = publisher;
        this.sessions = sessions;
    }

    @Override
    @Transactional
    public String handle(ResetPasswordCommand command) {
        String tokenValue = Objects.requireNonNull(command.token());

        PasswordResetToken token = tokenPort
            .findByTokenHash(OneTimeTokens.hash(tokenValue))
            .orElseThrow(() -> new DomainValidationException("Invalid token"));

        if (!token.isUsable())
            throw new DomainValidationException("Token expired or already used");

        UserId userId = Objects.requireNonNull(token.userId(), "userId must not be null");

        User user = userPort
            .findById(userId)
            .orElseThrow(() -> new IllegalStateException("User not found for password reset token"));

        user.changePassword(encoder, ruleEngine, command.newPassword());
        user.unlock(AccountUnlockedEvent.Reason.PASSWORD_RESET);   // the e-mail link proves ownership: a reset also lifts a lock from wrong passwords
        userPort.save(user); // senza questo la modifica andrebbe persa
        publisher.publish(user);

        token.markUsed();
        tokenPort.save(token);

        invalidateOtherTokens(token.userId());
        // whoever knew the old password is signed out everywhere
        sessions.endAllSessions(user.getUsername());
        return user.getUsername();
    }

    private void invalidateOtherTokens(UserId userId) {
        Objects.requireNonNull(userId, "userId must not be null");
        tokenPort.findAllByUserIdAndUsedFalse(userId)
            .forEach(t -> {
            t.markUsed();
            tokenPort.save(t);
        });
    }


}
