package com.alex.unijourneybackend.modules.password_policy.domain.rule;

import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordValidationResult;

public class LengthPasswordRule implements PasswordRule {

    private final int minLength;
    private final int maxLength;

    public LengthPasswordRule(int minLength, int maxLength) {
        if (minLength < 1) throw new IllegalArgumentException("minLength must be positive");
        if (maxLength < minLength) throw new IllegalArgumentException("maxLength must be >= minLength");
        this.minLength = minLength;
        this.maxLength = maxLength;
    }

    @Override
    public int priority() { return 1; }

    @Override
    public PasswordValidationResult validate(String password) {
        if (password.length() < minLength)
            return PasswordValidationResult.invalid("Password must be at least " + minLength + " characters");
        if (password.length() > maxLength)
            return PasswordValidationResult.invalid("Password must be at most " + maxLength + " characters");
        return PasswordValidationResult.valid();
    }


}
