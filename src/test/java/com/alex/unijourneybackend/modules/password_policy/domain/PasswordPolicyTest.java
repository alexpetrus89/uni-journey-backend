package com.alex.unijourneybackend.modules.password_policy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordPolicy;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.LengthPasswordRule;

class PasswordPolicyTest {

    @Test
    void rejectsInconsistentLimits() {
        assertThatThrownBy(() -> new PasswordPolicy(12, 8)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PasswordPolicy(0, 64)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void lengthRuleEnforcesBothBounds() {
        LengthPasswordRule rule = new LengthPasswordRule(12, 64);
        assertThat(rule.validate("a".repeat(11)).isValid()).isFalse();
        assertThat(rule.validate("a".repeat(12)).isValid()).isTrue();
        assertThat(rule.validate("a".repeat(64)).isValid()).isTrue();
        assertThat(rule.validate("a".repeat(65)).isValid()).isFalse();
    }

    @Test
    void whatBcryptWouldCutIsRefused() {
        LengthPasswordRule rule = new LengthPasswordRule(12, 64);
        assertThat(rule.validate("è".repeat(36)).isValid()).isTrue();
        assertThat(rule.validate("è".repeat(37)).isValid()).isFalse();
    }
}
