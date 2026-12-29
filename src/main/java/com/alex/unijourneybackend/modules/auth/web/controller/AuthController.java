package com.alex.unijourneybackend.modules.auth.web.controller;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.common.domain.exception.InvalidCredentialsException;
import com.alex.unijourneybackend.common.domain.exception.PasswordExpiredException;
import com.alex.unijourneybackend.common.domain.exception.RoleNotGrantedException;
import com.alex.unijourneybackend.common.domain.exception.TooManyRequestsException;
import com.alex.unijourneybackend.modules.auth.application.service.AuthenticationAudit;
import com.alex.unijourneybackend.modules.auth.application.service.LoginAttemptService;
import com.alex.unijourneybackend.modules.auth.application.service.RedirectLoginService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService.SessionAccount;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.device.DeviceCookie;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService;
import com.alex.unijourneybackend.modules.auth.web.dto.ActiveRoleRequest;
import com.alex.unijourneybackend.modules.auth.web.support.ClientIpResolver;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.web.dto.request.LoginRequest;
import com.alex.unijourneybackend.modules.user.web.dto.response.LoginResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "auth", description = "Authentication endpoints")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final AuthenticationManager manager;
    private final RedirectLoginService redirectService;
    private final LoginAttemptService attemptService;
    private final ClientIpResolver clientIpResolver;
    private final AccountSessionService sessions;
    private final AuthenticationAudit audit;
    private final CsrfTokenRepository csrfTokens;
    private final DeviceCookie deviceCookie;

    public AuthController(
        AuthenticationManager manager,
        RedirectLoginService redirectService,
        LoginAttemptService attemptService,
        ClientIpResolver clientIpResolver,
        AccountSessionService sessions,
        AuthenticationAudit audit,
        CsrfTokenRepository csrfTokens,
        DeviceCookie deviceCookie
    ) {
        this.manager = manager;
        this.redirectService = redirectService;
        this.attemptService = attemptService;
        this.clientIpResolver = clientIpResolver;
        this.sessions = sessions;
        this.audit = audit;
        this.csrfTokens = csrfTokens;
        this.deviceCookie = deviceCookie;
    }



    @Operation(summary = "Get current user info")
    @ApiResponse(responseCode = "200", description = "Authenticated")
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    @GetMapping("/me")
    public ResponseEntity<LoginResponse> me(Authentication authentication, HttpServletRequest request) {

        if (isAnonymous(authentication))
            return ResponseEntity.status(HttpServletResponse.SC_UNAUTHORIZED).build();

        // roles are reloaded: a profile added or removed since the login shows up here;
        // a closed or disabled account loses its session
        return sessions.current(authentication, request)
            .map(account -> ResponseEntity.ok(toResponse(account, "Authenticated")))
            .orElseGet(() -> ResponseEntity.status(HttpServletResponse.SC_UNAUTHORIZED).build());
    }


    @Operation(summary = "Choose the role the session acts with")
    @ApiResponse(responseCode = "200", description = "Active role changed")
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    @ApiResponse(responseCode = "403", description = "The account does not have that role (ROLE_NOT_GRANTED)")
    @PutMapping("/active-role")
    public ResponseEntity<LoginResponse> switchActiveRole(
        @Valid @RequestBody ActiveRoleRequest body,
        Authentication authentication,
        HttpServletRequest request
    ) {
        if (isAnonymous(authentication))
            return ResponseEntity.status(HttpServletResponse.SC_UNAUTHORIZED).build();

        RoleType role = RoleType.parse(body.role()).orElseThrow(() -> new RoleNotGrantedException(body.role()));
        SessionAccount account = sessions.switchActiveRole(authentication, role, request);
        audit.activeRoleChanged(account.username(), role.name(), clientIpResolver.resolve(request));
        return ResponseEntity.ok(toResponse(account, "Active role changed"));
    }


    @Operation(summary = "Redirect to role-based home page")
    @ApiResponse(responseCode = "302", description = "Redirect to role-based home page")
    @GetMapping("/profile")
    public void redirectProfile(Authentication authentication, HttpServletResponse response)
        throws IOException {

        // Case: user not logged or anonymous
        if (isAnonymous(authentication)) {
            response.sendRedirect("/login");
            return;
        }

        // Case: user authenticated → home of the active role, or the role chooser
        SessionAccount account = sessions.describe(authentication);
        response.sendRedirect(redirectService.resolveRedirectUrl(account.activeRole(), account.roles().size()));
    }


    @Operation(summary = "Login with username and password")
    @ApiResponse(responseCode = "200", description = "Login successful")
    @ApiResponse(responseCode = "401", description = "Invalid username or password")
    @ApiResponse(responseCode = "429", description = "Too many attempts")
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
        @Valid @RequestBody LoginRequest loginRequest,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {

        String ip = clientIpResolver.resolve(httpRequest);

        // blocca se IP ha superato i tentativi
        if (attemptService.isIpBlocked(ip))
            throw new TooManyRequestsException("Too many login attempts. Try again later.");
        String device = deviceCookie.read(httpRequest);

        try {
            UsernamePasswordAuthenticationToken token =
                new UsernamePasswordAuthenticationToken(loginRequest.username(), loginRequest.password());

            Authentication authentication = authenticate(token, attemptService.isPaused(loginRequest.username(), device));

            SessionAccount account = sessions.signIn(authentication, httpRequest);
            rotateCsrfToken(httpRequest, httpResponse);
            attemptService.onLoginSuccess(authentication.getName(), device);   // the stored username (case may differ from the typed one)
            deviceCookie.remember(authentication.getName(), httpRequest, httpResponse);
            audit.signedIn(authentication.getName(), "password", ip);

            // a single role is selected automatically (ADMIN once the second factor is proved);
            // with several the client asks which one
            return ResponseEntity.ok(toResponse(account, "Login successful"));

            } catch (InternalAuthenticationServiceException ex) {
                // NUOVO: errore interno (es. DB non raggiungibile in loadUserByUsername).
                // Non è un tentativo fallito: non va contato, altrimenti un'interruzione
                // del database potrebbe bloccare IP e account.
                // loggato (con stack trace) dall'handler globale come 503
                throw new DataAccessServiceException("Authentication service failure", ex);

            } catch (CredentialsExpiredException ex) {
                // Thrown only AFTER the password matched (post-authentication check of
                // DaoAuthenticationProvider): the caller knows the password, so a specific answer
                // reveals nothing and the attempt is not counted as a failure.
                logger.info("Login with an expired password for ip={}", ip);
                audit.signInFailed(loginRequest.username(), "PASSWORD_EXPIRED", ip);
                throw new PasswordExpiredException(ex);

            } catch (AuthenticationException ex) {
            /*
             * Tutti gli altri fallimenti di autenticazione — credenziali errate,
             * account bloccato, disabilitato —
             * restituiscono la STESSA risposta generica.
             *
             * Motivo: in Spring Security i controlli di stato account
             * (AccountStatusUserDetailsChecker) girano PRIMA della verifica
             * della password, dentro DaoAuthenticationProvider. Differenziare
             * i messaggi permetterebbe a un attaccante di inviare una password
             * qualsiasi e dedurre dall'errore che uno username esiste ed è
             * bloccato/disabilitato, senza averne indovinata nessuna.
             *
             * Lo stato specifico dell'account va comunicato fuori banda
             * (es. email all'intestatario), mai nella risposta di login.
             */
            logger.warn("Login failed for ip={} reason={}", ip, ex.getClass().getSimpleName());
            attemptService.onLoginFailure(ip, loginRequest.username(), device);
            // the audit keeps the real reason (bad password, locked, ...); the client never sees it
            audit.signInFailed(loginRequest.username(), ex.getClass().getSimpleName(), ip);
            throw new InvalidCredentialsException(ex);
        }
    }




    // =========================
    // private methods
    // =========================
    /**
     * During a pause the password is checked all the same and the answer thrown away, so that
     * neither the status nor the time tells a paused account from a wrong password.
     */
    private Authentication authenticate(UsernamePasswordAuthenticationToken token, boolean paused) {
        try {
            Authentication authentication = manager.authenticate(token);
            if (!paused) return authentication;
        } catch (InternalAuthenticationServiceException ex) {
            throw ex;
        } catch (AuthenticationException ex) {
            if (!paused) throw ex;
        }
        throw new LockedException("Password sign-ins to this account are paused");
    }

    /**
     * A new CSRF token after signing in, as Spring's CsrfAuthenticationStrategy does for its own
     * login filters (this login is a controller, so the strategy does not run): a token seen
     * before the login is useless afterwards. The new XSRF-TOKEN cookie goes out with this
     * response, the SPA sends it from its next request on.
     */
    private void rotateCsrfToken(HttpServletRequest request, HttpServletResponse response) {
        csrfTokens.saveToken(null, request, response);
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
    }


    static LoginResponse toResponse(SessionAccount account, String message) {
        return new LoginResponse(account.username(), account.roles(), account.activeRole(), account.secondFactor().name(), message);
    }


    private boolean isAnonymous(Authentication authentication) {

        return authentication == null
            || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal());
    }


}


