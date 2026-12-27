package com.alex.unijourneybackend.modules.mfa.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactorException;
import com.alex.unijourneybackend.modules.mfa.infrastructure.crypto.AesGcmSecretCipher;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class AesGcmSecretCipherTest {

    private static final byte[] SECRET = "a TOTP secret".getBytes(StandardCharsets.UTF_8);

    private final UserId account = UserId.newId();
    private final AesGcmSecretCipher cipher = new AesGcmSecretCipher(key(1));

    private static String key(int fill) {
        byte[] key = new byte[32];
        java.util.Arrays.fill(key, (byte) fill);
        return Base64.getEncoder().encodeToString(key);
    }

    @Test
    void decryptsWhatItEncryptedAndNeverTwiceTheSame() {
        String encrypted = cipher.encrypt(account, SECRET);
        assertThat(cipher.decrypt(account, encrypted)).isEqualTo(SECRET);
        assertThat(cipher.encrypt(account, SECRET)).isNotEqualTo(encrypted);
    }

    @Test
    void refusesAnotherAccountAnotherKeyAndAnAlteredValue() {
        String encrypted = cipher.encrypt(account, SECRET);
        byte[] altered = Base64.getDecoder().decode(encrypted.substring(3));
        altered[altered.length - 1] ^= 1;

        assertThatThrownBy(() -> cipher.decrypt(UserId.newId(), encrypted)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new AesGcmSecretCipher(key(2)).decrypt(account, encrypted)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> cipher.decrypt(account, "v1:" + Base64.getEncoder().encodeToString(altered))).isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "not base64 !", "c2hvcnQ=" })
    void withoutAValidKeyItAnswersNotConfigured(String key) {
        assertThatThrownBy(() -> new AesGcmSecretCipher(key).encrypt(account, SECRET))
            .isInstanceOfSatisfying(SecondFactorException.class, e -> assertThat(e.getCode()).isEqualTo(ErrorCode.SECOND_FACTOR_NOT_CONFIGURED));
    }
}
