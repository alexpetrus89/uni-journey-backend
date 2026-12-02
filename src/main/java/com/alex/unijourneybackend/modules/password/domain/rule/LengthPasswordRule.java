package com.alex.unijourneybackend.modules.password.domain.rule;

import com.alex.unijourneybackend.modules.password.domain.policy.PasswordRule;
import com.alex.unijourneybackend.modules.password.domain.policy.PasswordValidationResult;

public class LengthPasswordRule implements PasswordRule {

    private final int minLength;

    public LengthPasswordRule(int minLength) {
        if (minLength < 1) throw new IllegalArgumentException("minLength must be positive");
        this.minLength = minLength;
    }

    @Override
    public int priority() { return 1; }

    @Override
    public PasswordValidationResult validate(String password) {
        if (password.length() < minLength)
            return PasswordValidationResult.invalid("Password must be at least " + minLength + " characters");
        return PasswordValidationResult.valid();
    }


}
