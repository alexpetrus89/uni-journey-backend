package com.alex.unijourneybackend.modules.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.alex.unijourneybackend.modules.user.domain.model.SignInPause;

class SignInPauseTest {

    private static final Instant AT = Instant.parse("2026-12-28T10:00:00Z");

    @ParameterizedTest
    @CsvSource({ "5,1", "6,2", "7,4", "10,32", "11,60", "12,60", "99,60" })
    void thePauseDoublesUpToAnHour(int failures, long minutes) {
        assertThat(SignInPause.endOf(failures, AT)).isEqualTo(AT.plus(Duration.ofMinutes(minutes)));
        assertThat(SignInPause.endsByItself(failures)).isTrue();
    }

    @Test
    void aFewTypingMistakesCostNothing() {
        assertThat(SignInPause.endOf(4, AT)).isNull();
    }

    @Test
    void afterAHundredFailuresWaitingIsNotEnough() {
        assertThat(SignInPause.endOf(100, AT)).isAfter(AT.plus(Duration.ofDays(365)));
        assertThat(SignInPause.endsByItself(100)).isFalse();
    }
}
