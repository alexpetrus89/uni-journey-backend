package com.alex.unijourneybackend.common.application.token;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Tokens of the links sent by e-mail (password reset, account activation): 256 random bits for the
 * link, and their SHA-256, the only thing stored. A token is already unguessable, so a plain (unsalted, fast) hash is enough: it only has
 * to keep a database reader from using pending links.
 */
public final class OneTimeTokens {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private OneTimeTokens() {}

    /** A new token, URL safe (base64url without padding, 43 characters). */
    public static String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Hex SHA-256 of the token, as stored (same as PostgreSQL {@code encode(sha256(...), 'hex')}). */
    public static String hash(String token) {
        Objects.requireNonNull(token, "token must not be null");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);   // every JVM must provide it
        }
    }


}
