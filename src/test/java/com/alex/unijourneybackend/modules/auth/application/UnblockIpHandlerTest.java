package com.alex.unijourneybackend.modules.auth.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.auth.application.command.unblockip.UnblockIpCommand;
import com.alex.unijourneybackend.modules.auth.application.command.unblockip.UnblockIpHandler;
import com.alex.unijourneybackend.modules.auth.application.service.LoginAttemptService;

class UnblockIpHandlerTest {

    private final LoginAttemptService attempts = mock(LoginAttemptService.class);
    private final UnblockIpHandler handler = new UnblockIpHandler(attempts);

    @Test
    void unblocksABlockedIp() {
        when(attempts.unblockIp("10.0.0.7")).thenReturn(true);

        handler.handle(new UnblockIpCommand("10.0.0.7"));

        verify(attempts).unblockIp("10.0.0.7");
    }

    @Test
    void anIpThatIsNotBlockedIsNotFound() {
        when(attempts.unblockIp("10.0.0.7")).thenReturn(false);

        assertThatThrownBy(() -> handler.handle(new UnblockIpCommand("10.0.0.7")))
            .isInstanceOf(NoSuchElementException.class);
    }
}
