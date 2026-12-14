package com.alex.unijourneybackend.infrastructure.system;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

/** Restart and shutdown need the 6-digit PIN from Vault; wrong guesses lock the account for a while. */
class SystemControlPinTest {

    private static final String PIN = "123456";   // any 6 digits: the real one lives only in Vault

    private Instant now = Instant.parse("2026-12-12T10:00:00Z");
    private final Clock clock = new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    };

    @Test
    void theRightPinPasses() {
        assertThatCode(() -> new SystemControlPin(PIN, clock).verify("admin", PIN)).doesNotThrowAnyException();
    }

    @Test
    void aWrongPinIsRefused() {
        assertCode(() -> new SystemControlPin(PIN, clock).verify("admin", "654321"), ErrorCode.SYSTEM_PIN_INVALID);
    }

    @Test
    void withoutAValidConfiguredPinTheOperationsAreOff() {
        assertCode(() -> new SystemControlPin("", clock).verify("admin", PIN), ErrorCode.SYSTEM_PIN_NOT_CONFIGURED);
        assertCode(() -> new SystemControlPin("12345", clock).verify("admin", "12345"), ErrorCode.SYSTEM_PIN_NOT_CONFIGURED);
        assertCode(() -> new SystemControlPin("abcdef", clock).verify("admin", "abcdef"), ErrorCode.SYSTEM_PIN_NOT_CONFIGURED);
    }

    @Test
    void tooManyWrongPinsLockTheAccountEvenWithTheRightOne() {
        SystemControlPin guard = new SystemControlPin(PIN, clock);
        for (int i = 0; i < SystemControlPin.MAX_FAILURES; i++)
            assertCode(() -> guard.verify("admin", "000000"), ErrorCode.SYSTEM_PIN_INVALID);

        assertCode(() -> guard.verify("admin", PIN), ErrorCode.SYSTEM_PIN_LOCKED);
        // another administrator is not affected
        assertThatCode(() -> guard.verify("other-admin", PIN)).doesNotThrowAnyException();

        now = now.plus(SystemControlPin.WINDOW).plusSeconds(1);
        assertThatCode(() -> guard.verify("admin", PIN)).doesNotThrowAnyException();
    }

    @Test
    void theRightPinClearsEarlierMistakes() {
        SystemControlPin guard = new SystemControlPin(PIN, clock);
        for (int i = 0; i < SystemControlPin.MAX_FAILURES - 1; i++)
            assertCode(() -> guard.verify("admin", "000000"), ErrorCode.SYSTEM_PIN_INVALID);
        guard.verify("admin", PIN);

        assertCode(() -> guard.verify("admin", "000000"), ErrorCode.SYSTEM_PIN_INVALID);
        assertThatCode(() -> guard.verify("admin", PIN)).doesNotThrowAnyException();
    }

    private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOf(UniJourneyException.class)
            .extracting(e -> ((UniJourneyException) e).getCode()).isEqualTo(code);
    }
}
