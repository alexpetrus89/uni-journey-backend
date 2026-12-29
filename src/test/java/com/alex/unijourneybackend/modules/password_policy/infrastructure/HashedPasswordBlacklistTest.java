package com.alex.unijourneybackend.modules.password_policy.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import com.alex.unijourneybackend.modules.password_policy.infrastructure.blacklist.HashedPasswordBlacklist;
import com.alex.unijourneybackend.modules.password_policy.infrastructure.config.PasswordProperties;

/** The real list. ASVS 6.2.4 asks for at least the 3,000 most common passwords that the length rule accepts. */
class HashedPasswordBlacklistTest {

    private static final ClassPathResource LIST = new ClassPathResource("password-blacklist.txt");

    private final HashedPasswordBlacklist blacklist = new HashedPasswordBlacklist(new PasswordProperties(12, 64, LIST, List.of()));

    @Test
    void commonPasswordsAreRefusedWhateverTheCase() {
        assertThat(List.of("1q2w3e4r5t6y", "qwertyqwerty", "QwertyQwerty")).allMatch(blacklist::contains);
        assertThat(blacklist.contains("tortoise lamp granite")).isFalse();
    }

    @Test
    void theListIsLongEnough() throws IOException {
        assertThat(LIST.getContentAsString(java.nio.charset.StandardCharsets.US_ASCII).lines()).hasSizeGreaterThan(3_000);
    }
}
