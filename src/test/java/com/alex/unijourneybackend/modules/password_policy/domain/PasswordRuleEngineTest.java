package com.alex.unijourneybackend.modules.password_policy.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordValidationResult;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.BlacklistPasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.LengthPasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.RegexPasswordRule;

class PasswordRuleEngineTest {

    private final PasswordRuleEngine engine = new PasswordRuleEngine(List.of(
        new BlacklistPasswordRule(Set.of("Password123!")::contains),
        new RegexPasswordRule(".*\\d.*", "digit required", 12),
        new LengthPasswordRule(10, 64)));

    @Test
    void validPasswordPassesEveryRule() {
        assertThat(engine.validate("Unijourney2026!").isValid()).isTrue();
    }

    @Test
    void rulesRunInPriorityOrderAndTheFirstFailureWins() {
        PasswordValidationResult result = engine.validate("short");

        assertThat(result.isValid()).isFalse();
        assertThat(result.getMessage()).contains("at least 10");
    }

    @Test
    void blacklistedPasswordIsRejected() {
        assertThat(engine.validate("Password123!").isValid()).isFalse();
    }
}
