package com.alex.unijourneybackend.modules.password_policy.domain.rule;

import java.nio.charset.StandardCharsets;

import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordValidationResult;

public class LengthPasswordRule implements PasswordRule {

    private static final int BCRYPT_BYTES = 72;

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
        // bcrypt would ignore the rest: two different passwords would open the same account
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_BYTES)
            return PasswordValidationResult.invalid("Password is too long: accented letters and symbols count more than one character");
        return PasswordValidationResult.valid();
    }


}
