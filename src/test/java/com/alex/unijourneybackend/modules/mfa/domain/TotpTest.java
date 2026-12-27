package com.alex.unijourneybackend.modules.mfa.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.alex.unijourneybackend.modules.mfa.domain.service.Base32;
import com.alex.unijourneybackend.modules.mfa.domain.service.Totp;

class TotpTest {

    /** Secret of the test vectors in RFC 6238, appendix B. */
    private static final byte[] SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @ParameterizedTest(name = "at {0} s: {1}")
    @CsvSource({ "59,287082", "1111111109,081804", "1111111111,050471", "1234567890,005924", "2000000000,279037", "20000000000,353130" })
    void rfc6238Vectors(long seconds, String lastSixDigits) {
        assertThat(Totp.codeAt(SECRET, Totp.stepAt(Instant.ofEpochSecond(seconds)))).isEqualTo(lastSixDigits);
    }

    @Test
    void theNeighbouringStepsAreAcceptedAndNoOther() {
        Instant now = Instant.ofEpochSecond(1_234_567_890);
        long step = Totp.stepAt(now);

        for (long drift = -1; drift <= 1; drift++)
            assertThat(Totp.matchingStep(SECRET, Totp.codeAt(SECRET, step + drift), now)).hasValue(step + drift);
        assertThat(Totp.matchingStep(SECRET, Totp.codeAt(SECRET, step - 2), now)).isEmpty();
        assertThat(Totp.matchingStep(SECRET, Totp.codeAt(SECRET, step + 2), now)).isEmpty();
        assertThat(Totp.matchingStep(SECRET, "", now)).isEmpty();
        assertThat(Totp.matchingStep(SECRET, null, now)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({ "f,MY", "fo,MZXQ", "foo,MZXW6", "foob,MZXW6YQ", "fooba,MZXW6YTB", "foobar,MZXW6YTBOI" })
    void rfc4648Base32Vectors(String plain, String encoded) {
        byte[] bytes = plain.getBytes(StandardCharsets.US_ASCII);
        assertThat(Base32.encode(bytes)).isEqualTo(encoded);
        assertThat(Base32.decode(encoded)).isEqualTo(bytes);
    }

    @Test
    void secretsAreLongRandomAndSurviveTheEncoding() {
        byte[] secret = Totp.newSecret();
        assertThat(secret).hasSize(20).isNotEqualTo(Totp.newSecret());
        assertThat(Base32.decode(Base32.encode(secret))).isEqualTo(secret);
        assertThatThrownBy(() -> Base32.decode("A1")).isInstanceOf(IllegalArgumentException.class);
    }
}
