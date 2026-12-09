package com.alex.unijourneybackend.modules.password.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.password.application.support.ResetTokens;

class ResetTokensTest {

    @Test
    void tokensAreLongRandomAndUrlSafe() {
        String token = ResetTokens.newToken();

        assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(ResetTokens.newToken()).isNotEqualTo(token);
    }

    /** Same value as PostgreSQL's encode(sha256(convert_to(token, 'UTF8')), 'hex') used by V17. */
    @Test
    void theHashIsTheHexSha256OfTheToken() {
        assertThat(ResetTokens.hash("abc"))
            .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(ResetTokens.hash("abc")).isNotEqualTo("abc");
    }
}
