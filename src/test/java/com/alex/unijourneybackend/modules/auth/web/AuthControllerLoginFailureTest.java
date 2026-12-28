package com.alex.unijourneybackend.modules.auth.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.infrastructure.web.error.ErrorLogger;
import com.alex.unijourneybackend.infrastructure.web.error.GlobalExceptionHandler;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.modules.auth.application.service.AuthenticationAudit;
import com.alex.unijourneybackend.modules.auth.application.port.out.KnownDevices;
import com.alex.unijourneybackend.modules.auth.application.service.LoginAttemptService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.device.DeviceCookie;
import com.alex.unijourneybackend.modules.auth.application.service.RedirectLoginService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactors;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.RedisAccountSessionRegistry;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import com.alex.unijourneybackend.modules.auth.web.controller.AuthController;
import com.alex.unijourneybackend.modules.auth.web.support.ClientIpResolver;

/** POST /auth/login failures: one generic answer, except an expired (but right) password. */
class AuthControllerLoginFailureTest {

    private static final String BODY = "{\"username\":\"mario.rossi@example.com\",\"password\":\"Secret!2026x\"}";
    private static final String IP = "203.0.113.7";

    private final AuthenticationManager manager = mock(AuthenticationManager.class);
    private final LoginAttemptService attempts = mock(LoginAttemptService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ClientIpResolver ips = mock(ClientIpResolver.class);
        when(ips.resolve(any())).thenReturn(IP);
        AuthController controller = new AuthController(manager, mock(RedirectLoginService.class), attempts, ips,
            new AccountSessionService(mock(UserDetailsService.class), mock(RedisAccountSessionRegistry.class),
                mock(SecondFactors.class), Clock.systemUTC()),
            mock(AuthenticationAudit.class), mock(CsrfTokenRepository.class), new DeviceCookie(mock(KnownDevices.class)));
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new GlobalExceptionHandler(
                new ProblemDetailFactory(Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC)), new ErrorLogger()))
            .build();
    }

    private void login(Exception failure, String expectedCode) throws Exception {
        when(manager.authenticate(any())).thenThrow(failure);
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value(expectedCode));
    }

    @Test
    void anExpiredPasswordGetsItsOwnCodeAndIsNotCountedAsAFailure() throws Exception {
        login(new CredentialsExpiredException("expired"), "PASSWORD_EXPIRED");

        verify(attempts, never()).onLoginFailure(any(), any(), any());
    }

    @Test
    void aWrongPasswordStaysGenericAndIsCounted() throws Exception {
        login(new BadCredentialsException("bad"), "INVALID_CREDENTIALS");

        verify(attempts).onLoginFailure(IP, "mario.rossi@example.com", null);
    }

    @Test
    void duringAPauseTheRightPasswordLooksLikeAWrongOne() throws Exception {
        when(attempts.isPaused("mario.rossi@example.com", null)).thenReturn(true);
        when(manager.authenticate(any())).thenReturn(mock(Authentication.class));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
            .andExpect(header().doesNotExist("Set-Cookie"));

        // the password was checked all the same: the time of the answer does not tell a pause either
        verify(manager).authenticate(any());
    }

    @Test
    void duringAPauseAnExpiredPasswordIsNotRevealed() throws Exception {
        when(attempts.isPaused("mario.rossi@example.com", null)).thenReturn(true);

        login(new CredentialsExpiredException("expired"), "INVALID_CREDENTIALS");
    }
}
