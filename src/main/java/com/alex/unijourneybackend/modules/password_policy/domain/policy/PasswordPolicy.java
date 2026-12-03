package com.alex.unijourneybackend.modules.password_policy.domain.policy;

import java.util.Objects;

/**
 * The configurable part of the password rules, shared by the rule engine and by clients
 * (GET /api/v1/password/policy) so the frontend checklist never drifts from the backend.
 * Upper case, lower case and digit are always required.
 */
public record PasswordPolicy(int minLength, int maxLength, String specialCharacters) {

    public PasswordPolicy {
        if (minLength < 1) throw new IllegalArgumentException("minLength must be positive");
        if (maxLength < minLength) throw new IllegalArgumentException("maxLength must be >= minLength");
        Objects.requireNonNull(specialCharacters, "specialCharacters must not be null");
        if (specialCharacters.isBlank()) throw new IllegalArgumentException("specialCharacters must not be blank");
    }

    /** Regex matching a password that contains at least one of {@link #specialCharacters()}. */
    public String specialCharacterRegex() {
        StringBuilder set = new StringBuilder();
        specialCharacters.chars().forEach(c -> set.append('\\').append((char) c));
        return ".*[" + set + "].*";
    }
}
