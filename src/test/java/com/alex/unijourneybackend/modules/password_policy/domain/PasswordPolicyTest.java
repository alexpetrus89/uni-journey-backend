package com.alex.unijourneybackend.modules.password_policy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordPolicy;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.LengthPasswordRule;

class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy(12, 64, "!@#$%^&*()");

    @Test
    void specialCharacterRegexMatchesEveryConfiguredCharacterAndNothingElse() {
        for (char c : "!@#$%^&*()".toCharArray())
            assertThat(("Abcdefgh1" + c).matches(policy.specialCharacterRegex())).as("char %s", c).isTrue();
        assertThat("Abcdefgh1-_.".matches(policy.specialCharacterRegex())).isFalse();
    }

    @Test
    void rejectsInconsistentLimits() {
        assertThatThrownBy(() -> new PasswordPolicy(12, 8, "!")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PasswordPolicy(12, 64, " ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void lengthRuleEnforcesBothBounds() {
        LengthPasswordRule rule = new LengthPasswordRule(12, 64);
        assertThat(rule.validate("a".repeat(11)).isValid()).isFalse();
        assertThat(rule.validate("a".repeat(12)).isValid()).isTrue();
        assertThat(rule.validate("a".repeat(64)).isValid()).isTrue();
        assertThat(rule.validate("a".repeat(65)).isValid()).isFalse();
    }
}
