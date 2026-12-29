package com.alex.unijourneybackend.modules.password_policy.domain.policy;

/**
 * The configurable part of the password rules, shared by the rule engine and by clients
 * (GET /api/v1/password/policy) so the frontend checklist never drifts from the backend.
 */
public record PasswordPolicy(int minLength, int maxLength) {

    public PasswordPolicy {
        if (minLength < 1) throw new IllegalArgumentException("minLength must be positive");
        if (maxLength < minLength) throw new IllegalArgumentException("maxLength must be >= minLength");
    }
}
