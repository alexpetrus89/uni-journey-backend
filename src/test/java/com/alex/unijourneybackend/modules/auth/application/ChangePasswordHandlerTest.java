package com.alex.unijourneybackend.modules.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.application.port.out.AccountSessionsPort;
import com.alex.unijourneybackend.common.domain.exception.TooManyRequestsException;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.auth.application.command.changepassword.ChangePasswordCommand;
import com.alex.unijourneybackend.modules.auth.application.command.changepassword.ChangePasswordHandler;
import com.alex.unijourneybackend.modules.auth.application.command.changepassword.WrongCurrentPasswordException;
import com.alex.unijourneybackend.modules.auth.application.port.out.LoginAttemptCounter;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.port.PasswordEncoderPort;

class ChangePasswordHandlerTest {

    private static final String HOLDER = "ada@unijourney.test";

    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final PasswordEncoderPort encoder = mock(PasswordEncoderPort.class);
    private final PasswordRuleEngine rules = mock(PasswordRuleEngine.class);
    private final LoginAttemptCounter failures = mock(LoginAttemptCounter.class);
    private final AccountSessionsPort sessions = mock(AccountSessionsPort.class);
    private final User user = mock(User.class);
    private final ChangePasswordHandler handler = new ChangePasswordHandler(
        users, encoder, rules, failures, sessions, mock(PendingDomainEventsPublisher.class));

    @BeforeEach
    void anAccount() {
        when(users.findByUsername(HOLDER)).thenReturn(Optional.of(user));
        when(user.getUsername()).thenReturn(HOLDER);
        when(user.getEncodedPasswordForAuth()).thenReturn("stored");
        when(encoder.matches("the current one", "stored")).thenReturn(true);
    }

    @Test
    void theNewPasswordIsSavedAndEverySessionEnds() {
        handler.handle(command("the current one"));

        var order = inOrder(user, users, sessions);
        order.verify(user).changePassword(encoder, rules, "a new long one");
        order.verify(users).save(user);
        order.verify(sessions).endAllSessions(HOLDER);
    }

    @Test
    void aWrongCurrentPasswordChangesNothingAndIsCounted() {
        assertThatThrownBy(() -> handler.handle(command("a guess"))).isInstanceOf(WrongCurrentPasswordException.class);

        verify(failures).recordFailure(eq("password-change:" + HOLDER), any(), eq(5), any());
        nothingChanged();
    }

    @Test
    void afterTooManyGuessesEvenTheRightOneIsRefused() {
        when(failures.isBlocked("password-change:" + HOLDER)).thenReturn(true);

        assertThatThrownBy(() -> handler.handle(command("the current one"))).isInstanceOf(TooManyRequestsException.class);
        nothingChanged();
        verify(failures, never()).recordFailure(any(), any(), anyInt(), any());
    }

    @Test
    void theCommandNeverShowsThePasswords() {
        assertThat(command("the current one").toString()).doesNotContain("current one", "new long one");
    }

    private void nothingChanged() {
        verify(users, never()).save(any());
        verify(sessions, never()).endAllSessions(any());
    }

    private static ChangePasswordCommand command(String current) {
        return new ChangePasswordCommand(HOLDER, current, "a new long one");
    }
}
