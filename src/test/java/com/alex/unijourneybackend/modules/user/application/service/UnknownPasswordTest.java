package com.alex.unijourneybackend.modules.user.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The placeholder password of an account created by an administrator passes the policy and is never reused. */
class UnknownPasswordTest {

    @Test
    void satisfiesThePolicyCharacterClassesAndLength() {
        String password = AccountService.unknownPassword();

        assertThat(password).hasSizeBetween(12, 64)
            .matches(".*[A-Z].*").matches(".*[a-z].*").matches(".*\\d.*").matches(".*[!@#$%^&*()].*");
    }

    @Test
    void isDifferentEveryTime() {
        assertThat(AccountService.unknownPassword()).isNotEqualTo(AccountService.unknownPassword());
    }
}
