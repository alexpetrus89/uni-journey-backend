package com.alex.unijourneybackend.infrastructure.system.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.infrastructure.system.SystemControlPin;
import com.alex.unijourneybackend.infrastructure.system.UniJourneySystemManager;

/** Nothing stops without the right PIN, and the PIN never shows up in a command's text. */
class SystemControlHandlersTest {

    private final UniJourneySystemManager system = mock(UniJourneySystemManager.class);
    private final SystemControlPin pin = new SystemControlPin("123456");

    @Test
    void restartWithTheRightPin() {
        new RestartApplicationHandler(system, pin).handle(new RestartApplicationCommand("123456"));

        verify(system).restart();
    }

    @Test
    void aWrongPinStopsNothing() {
        assertThatThrownBy(() -> new RestartApplicationHandler(system, pin).handle(new RestartApplicationCommand("000000")));
        assertThatThrownBy(() -> new ShutdownApplicationHandler(system, pin).handle(new ShutdownApplicationCommand("000000")));

        verify(system, never()).restart();
        verify(system, never()).shutdown();
    }

    @Test
    void shutdownWithTheRightPin() {
        new ShutdownApplicationHandler(system, pin).handle(new ShutdownApplicationCommand("123456"));

        verify(system).shutdown();
    }

    @Test
    void thePinIsMaskedInLogs() {
        assertThat(new RestartApplicationCommand("123456").toString()).doesNotContain("123456");
        assertThat(new ShutdownApplicationCommand("123456").toString()).doesNotContain("123456");
    }
}
