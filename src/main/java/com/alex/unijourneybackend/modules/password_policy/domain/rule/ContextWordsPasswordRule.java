package com.alex.unijourneybackend.modules.password_policy.domain.rule;

import java.util.List;
import java.util.Locale;

import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordValidationResult;

/** Refuses a password with the name of the application or of its world in it: the first an attacker tries here. */
public class ContextWordsPasswordRule implements PasswordRule {

    private final List<String> words;

    public ContextWordsPasswordRule(List<String> words) {
        this.words = words.stream().map(word -> word.toLowerCase(Locale.ROOT)).toList();
    }

    @Override
    public int priority() { return 4; }

    @Override
    public PasswordValidationResult validate(String password) {
        String lower = password.toLowerCase(Locale.ROOT);
        return words.stream().anyMatch(lower::contains)
            ? PasswordValidationResult.invalid("Password must not contain the name of the application or of the university")
            : PasswordValidationResult.valid();
    }
}
