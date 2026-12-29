package com.alex.unijourneybackend.modules.password_policy.infrastructure.blacklist;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordBlacklist;
import com.alex.unijourneybackend.modules.password_policy.infrastructure.config.PasswordProperties;

/**
 * The common passwords, kept as the first 64 bits of their SHA-256 in a sorted array: 44,000 of them take
 * 350 KB and a look-up is 16 comparisons. Upper and lower case count as the same password.
 */
@Component
public class HashedPasswordBlacklist implements PasswordBlacklist {

    private final long[] digests;

    public HashedPasswordBlacklist(PasswordProperties properties) {
        try {
            digests = properties.blacklist().getContentAsString(StandardCharsets.US_ASCII).lines()
                .filter(line -> !line.startsWith("#"))
                .mapToLong(line -> Long.parseUnsignedLong(line, 16))
                .sorted()
                .toArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the common passwords", e);
        }
        if (digests.length == 0) throw new IllegalStateException("The list of common passwords is empty");
    }

    @Override
    public boolean contains(String password) {
        return Arrays.binarySearch(digests, digest(password.toLowerCase(Locale.ROOT))) >= 0;
    }

    private static long digest(String text) {
        try {
            return ByteBuffer.wrap(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))).getLong();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is mandatory in every Java platform", e);
        }
    }
}
