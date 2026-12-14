package com.alex.unijourneybackend.modules.user.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.PasswordAlreadyUsedException;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordValidationResult;
import com.alex.unijourneybackend.modules.user.domain.port.PasswordEncoderPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.AccountState;

final class Credentials {

    static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int HISTORY_LIMIT = 5;
    private static final int PASSWORD_VALIDITY_DAYS = 90;

    private String password;
    private AccountState accountState;
    private final List<PasswordHistoryEntry> passwordHistory;
    private int failedLoginAttempts;
    private Instant lastFailedLogin;

    private Credentials(
        String password,
        AccountState state,
        List<PasswordHistoryEntry> history,
        int failedLoginAttempts,
        Instant lastFailedLogin
    ) {
        this.password = password;
        this.accountState = state;
        this.passwordHistory = history;
        this.failedLoginAttempts = failedLoginAttempts;
        this.lastFailedLogin = lastFailedLogin;
    }

    static Credentials createNew() {
        return new Credentials(null, AccountState.active(), new ArrayList<>(), 0, null);
    }

    static Credentials restore(CredentialsSnapshot s) {
        return new Credentials(
            s.password(),
            s.accountState(),
            new ArrayList<>(s.passwordHistory()),
            s.failedLoginAttempts(),
            s.lastFailedLogin()
        );
    }

    CredentialsSnapshot snapshot() {
        return new CredentialsSnapshot(password, accountState, passwordHistory, failedLoginAttempts, lastFailedLogin);
    }

    // ----- queries

    String password() { return password; }
    boolean isLocked() { return accountState.isLocked(); }
    boolean isActive() { return accountState.isEnabled(); }
    boolean hasValidCredentials() { return accountState.credentialsValid(); }
    int failedLoginAttempts() { return failedLoginAttempts; }
    Instant lastFailedLogin() { return lastFailedLogin; }
    LocalDate passwordExpiresOn() { return accountState.credentialsExpirationDate(); }

    // ----- password
    void changePassword(PasswordEncoderPort encoder, PasswordRuleEngine ruleEngine, String rawPassword) {
        ensureNotReused(encoder, rawPassword);
        applyNewPassword(encoder, ruleEngine, rawPassword);
    }

    void encodePassword(PasswordEncoderPort encoder, PasswordRuleEngine ruleEngine, String rawPassword) {
        applyNewPassword(encoder, ruleEngine, rawPassword);
    }

    // ----- login
    /** @return true se questo tentativo ha appena bloccato l'account */
    boolean registerFailedLogin() {
        failedLoginAttempts++;
        lastFailedLogin = Instant.now();
        if (failedLoginAttempts >= MAX_FAILED_ATTEMPTS && !accountState.isLocked()) {
            accountState = accountState.lock();
            return true;
        }
        return false;
    }

    void unlock() {
        accountState = accountState.unlock();
        failedLoginAttempts = 0;
    }

    void resetLoginAttempts() { failedLoginAttempts = 0; }

    // ----- private
    private void applyNewPassword(PasswordEncoderPort encoder, PasswordRuleEngine ruleEngine, String raw) {
        Objects.requireNonNull(encoder, "encoder must not be null");
        Objects.requireNonNull(raw, "Raw password cannot be null");
        PasswordValidationResult result = ruleEngine.validate(raw);
        if (!result.isValid()) throw new DomainValidationException(result.getMessage());
        String encoded = encoder.encode(raw);
        passwordHistory.add(PasswordHistoryEntry.of(encoded));
        password = encoded;
        accountState = accountState.withExpiration(LocalDate.now(ZoneId.systemDefault()).plusDays(PASSWORD_VALIDITY_DAYS));
        enforceHistoryLimit();
    }

    private void ensureNotReused(PasswordEncoderPort encoder, String rawPassword) {
        Objects.requireNonNull(encoder, "encoder must not be null");
        Objects.requireNonNull(rawPassword, "Raw password cannot be null");
        for (PasswordHistoryEntry h : passwordHistory) {
            String encodedPassword = h.encodedPassword();
            if (encodedPassword != null && encoder.matches(rawPassword, encodedPassword))
                throw new PasswordAlreadyUsedException();
        }
    }

    private void enforceHistoryLimit() {
        if (passwordHistory.size() <= HISTORY_LIMIT) return;
        passwordHistory.sort((first, second) -> first.changedAt().compareTo(second.changedAt()));
        passwordHistory.subList(0, passwordHistory.size() - HISTORY_LIMIT).clear();
    }


}
