package com.alex.unijourneybackend.modules.mfa.domain.service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.OptionalLong;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Time-based one-time passwords (RFC 6238 on top of HOTP, RFC 4226): server and phone share a
 * secret K and both compute {@code HMAC-SHA1(K, step)}, truncated to 6 digits, where the step is
 * the number of 30-second periods since 1970.
 * <p>
 * SHA-1 because authenticator apps commonly ignore any other choice; the known attacks on SHA-1
 * are collisions, which do not weaken HMAC. The previous and the next step are accepted too (clock
 * drift and typing time): a random guess succeeds with probability 3 in a million.
 */
public final class Totp {

    public static final int PERIOD_SECONDS = 30;
    public static final int DIGITS = 6;
    /** 160 bits, the length RFC 4226 recommends (that of the HMAC-SHA1 output). */
    static final int SECRET_BYTES = 20;
    private static final int DRIFT_STEPS = 1;
    private static final int MODULUS = 1_000_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Totp() { }

    public static byte[] newSecret() {
        byte[] secret = new byte[SECRET_BYTES];
        RANDOM.nextBytes(secret);
        return secret;
    }

    public static long stepAt(Instant instant) {
        return Math.floorDiv(instant.getEpochSecond(), (long) PERIOD_SECONDS);
    }

    /** The code of one step, with its leading zeros. */
    public static String codeAt(byte[] secret, long step) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1"); // NOSONAR java:S4790: HMAC is not affected by SHA-1 collisions (see above)
            mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
            // dynamic truncation (RFC 4226, 5.3): 31 bits at the offset given by the last nibble
            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ByteBuffer.wrap(hash, offset, Integer.BYTES).getInt() & 0x7FFFFFFF;
            return String.format("%0" + DIGITS + "d", binary % MODULUS);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA1 is not available", e);   // every JVM must provide it
        }
    }

    /** The step whose code is {@code code}, among the current one and its neighbours. */
    public static OptionalLong matchingStep(byte[] secret, String code, Instant now) {
        if (code == null) return OptionalLong.empty();
        byte[] given = code.getBytes(StandardCharsets.UTF_8);
        long current = stepAt(now);
        OptionalLong match = OptionalLong.empty();
        // every step is compared, in constant time: the answer's timing tells nothing
        for (long step = current - DRIFT_STEPS; step <= current + DRIFT_STEPS; step++)
            if (MessageDigest.isEqual(codeAt(secret, step).getBytes(StandardCharsets.UTF_8), given))
                match = OptionalLong.of(step);
        return match;
    }


}
