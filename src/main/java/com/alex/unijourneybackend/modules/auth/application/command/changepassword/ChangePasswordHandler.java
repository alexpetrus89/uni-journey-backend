package com.alex.unijourneybackend.modules.auth.application.command.changepassword;

import java.time.Duration;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.port.out.AccountSessionsPort;
import com.alex.unijourneybackend.common.domain.exception.TooManyRequestsException;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.auth.application.port.out.LoginAttemptCounter;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.port.PasswordEncoderPort;

/**
 * The current password is asked again although the session is open: who finds a computer left signed in, or
 * steals a session, must not be able to keep the account. For the same reason the wrong ones are counted, on
 * their own, so that nobody can use this to stop the holder's sign-ins. Every session ends, this one too, as
 * after a reset.
 */
@Service
public class ChangePasswordHandler implements CommandHandler<ChangePasswordCommand, Void> {

    static final String KEY_PREFIX = "password-change:";
    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final UserRepositoryPort users;
    private final PasswordEncoderPort encoder;
    private final PasswordRuleEngine rules;
    private final LoginAttemptCounter failures;
    private final AccountSessionsPort sessions;
    private final PendingDomainEventsPublisher publisher;

    public ChangePasswordHandler(
        UserRepositoryPort users,
        PasswordEncoderPort encoder,
        PasswordRuleEngine rules,
        LoginAttemptCounter failures,
        AccountSessionsPort sessions,
        PendingDomainEventsPublisher publisher
    ) {
        this.users = users;
        this.encoder = encoder;
        this.rules = rules;
        this.failures = failures;
        this.sessions = sessions;
        this.publisher = publisher;
    }

    @Override
    @Transactional
    public Void handle(ChangePasswordCommand command) {
        String key = KEY_PREFIX + command.username();
        if (failures.isBlocked(key))
            throw new TooManyRequestsException("Too many wrong passwords. Try again in 15 minutes.");

        User user = users.findByUsername(command.username())
            .orElseThrow(() -> new NoSuchElementException("No account for the signed-in user"));
        if (!encoder.matches(command.currentPassword(), user.getEncodedPasswordForAuth())) {
            failures.recordFailure(key, WINDOW, MAX_FAILURES, WINDOW);
            throw new WrongCurrentPasswordException();
        }

        user.changePassword(encoder, rules, command.newPassword());
        users.save(user);
        publisher.publish(user);
        sessions.endAllSessions(user.getUsername());
        return null;
    }
}
