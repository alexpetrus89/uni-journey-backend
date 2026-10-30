package com.alex.unijourneybackend.modules.password.domain.model;

import java.time.Instant;

public record PasswordHistoryEntry(String encodedPassword, Instant changedAt) {

    public static PasswordHistoryEntry of(String encoded) {
        return new PasswordHistoryEntry(encoded, Instant.now());
    }


}
