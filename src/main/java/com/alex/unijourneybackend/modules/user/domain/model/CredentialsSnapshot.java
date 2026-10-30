package com.alex.unijourneybackend.modules.user.domain.model;

import java.time.Instant;
import java.util.List;

import com.alex.unijourneybackend.modules.password.domain.model.PasswordHistoryEntry;
import com.alex.unijourneybackend.modules.user.domain.valueobject.AccountState;

public record CredentialsSnapshot(
    String password,
    AccountState accountState,
    List<PasswordHistoryEntry> passwordHistory,
    int failedLoginAttempts,
    Instant lastFailedLogin
) {
    public CredentialsSnapshot { passwordHistory = List.copyOf(passwordHistory); }
}
