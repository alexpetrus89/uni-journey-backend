package com.alex.unijourneybackend.modules.mfa.domain.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;

import com.alex.unijourneybackend.modules.mfa.domain.service.Base32;

/**
 * A one-time recovery code as stored: salt and SHA-256, never the code. 80 random bits (NIST SP
 * 800-63B-4 asks for at least 64): too many to guess, also offline, so a fast hash is enough; the
 * salt is required below 112 bits.
 */
public record RecoveryCode(String salt, String hash, Instant usedAt) {

    static final int CODE_BYTES = 10;
    private static final int SALT_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    public RecoveryCode {
        Objects.requireNonNull(salt, "salt must not be null");
        Objects.requireNonNull(hash, "hash must not be null");
    }

    /** A new code to show once: {@code ABCD-EFGH-IJKL-MNOP}. */
    static String newCode() {
        byte[] bytes = new byte[CODE_BYTES];
        RANDOM.nextBytes(bytes);
        return String.join("-", Base32.encode(bytes).split("(?<=\\G.{4})"));
    }

    static RecoveryCode of(String code) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        String hex = HexFormat.of().formatHex(salt);
        return new RecoveryCode(hex, hash(hex, code), null);
    }

    boolean unused() { return usedAt == null; }

    boolean matches(String code) {
        return unused() && MessageDigest.isEqual(
            hash.getBytes(StandardCharsets.UTF_8), hash(salt, code).getBytes(StandardCharsets.UTF_8));
    }

    RecoveryCode usedAt(Instant when) { return new RecoveryCode(salt, hash, when); }

    private static String hash(String salt, String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(HexFormat.of().parseHex(salt));
            return HexFormat.of().formatHex(digest.digest(normalize(code).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);   // every JVM must provide it
        }
    }

    /** Copied by hand: case, spaces and dashes don't count, and 0, 1, 8 (not in Base32) are the letters they look like. */
    private static String normalize(String code) {
        return code.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "").replace('0', 'O').replace('1', 'I').replace('8', 'B');
    }
}
