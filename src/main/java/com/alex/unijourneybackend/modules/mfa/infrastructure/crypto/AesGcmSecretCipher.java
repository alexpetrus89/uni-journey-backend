package com.alex.unijourneybackend.modules.mfa.infrastructure.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactorException;
import com.alex.unijourneybackend.modules.mfa.application.port.out.SecretCipherPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * AES-256-GCM: confidentiality and integrity. The account id is the additional authenticated data,
 * so a row copied onto another account does not decrypt. Stored as {@code v1:base64(nonce || ciphertext || tag)};
 * the prefix leaves room for a second key.
 * <p>
 * The key comes from Vault only ({@code MFA_ENCRYPTION_KEY}, docker/vault/setup-mfa.ps1). Without a
 * valid one the application starts, and enrolling or using a TOTP answers 503.
 */
@Component
public class AesGcmSecretCipher implements SecretCipherPort {

    private static final Logger log = LoggerFactory.getLogger(AesGcmSecretCipher.class);
    private static final String PREFIX = "v1:";
    private static final int KEY_BYTES = 32;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec key;

    public AesGcmSecretCipher(@Value("${app.mfa.encryption-key:}") String base64Key) {
        this.key = parse(base64Key);
    }

    private static SecretKeySpec parse(String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            log.warn("No MFA_ENCRYPTION_KEY configured: administrators cannot set up or use a TOTP code");
            return null;
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(base64Key.trim());
            if (bytes.length == KEY_BYTES) return new SecretKeySpec(bytes, "AES");
        } catch (IllegalArgumentException _) {
            // same message as a wrong length; the value itself is never logged
        }
        log.error("MFA_ENCRYPTION_KEY must be 32 bytes in Base64: administrators cannot set up or use a TOTP code");
        return null;
    }

    @Override
    public String encrypt(UserId accountId, byte[] secret) {
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        try {
            byte[] sealed = cipher(Cipher.ENCRYPT_MODE, accountId, nonce).doFinal(secret);
            return PREFIX + Base64.getEncoder().encodeToString(
                ByteBuffer.allocate(NONCE_BYTES + sealed.length).put(nonce).put(sealed).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("A TOTP secret could not be encrypted", e);
        }
    }

    @Override
    public byte[] decrypt(UserId accountId, String encrypted) {
        if (!encrypted.startsWith(PREFIX)) throw new IllegalStateException("Unknown format of an encrypted TOTP secret");
        byte[] data = Base64.getDecoder().decode(encrypted.substring(PREFIX.length()));
        byte[] nonce = new byte[NONCE_BYTES];
        ByteBuffer.wrap(data).get(nonce);
        try {
            return cipher(Cipher.DECRYPT_MODE, accountId, nonce).doFinal(data, NONCE_BYTES, data.length - NONCE_BYTES);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("A TOTP secret could not be decrypted: changed key or altered row", e);
        }
    }

    private Cipher cipher(int mode, UserId accountId, byte[] nonce) throws GeneralSecurityException {
        if (key == null) throw new SecondFactorException(ErrorCode.SECOND_FACTOR_NOT_CONFIGURED);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
        cipher.updateAAD(accountId.toString().getBytes(StandardCharsets.UTF_8));
        return cipher;
    }
}
