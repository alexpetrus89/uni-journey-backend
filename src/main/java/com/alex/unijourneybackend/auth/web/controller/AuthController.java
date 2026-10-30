package com.alex.unijourneybackend.auth.web.controller;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.auth.application.service.LoginAttemptService;
import com.alex.unijourneybackend.auth.application.service.RedirectLoginService;
import com.alex.unijourneybackend.auth.web.support.ClientIpResolver;
import com.alex.unijourneybackend.auth.web.support.RoleConstants;
import com.alex.unijourneybackend.modules.user.web.dto.request.LoginRequest;
import com.alex.unijourneybackend.modules.user.web.dto.response.LoginResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@Tag(name = "auth", description = "Authentication endpoints")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final AuthenticationManager manager;
    private final RedirectLoginService redirectService;
    private final LoginAttemptService attemptService;
    private final ClientIpResolver clientIpResolver;

    public AuthController(
        AuthenticationManager manager,
        RedirectLoginService redirectService,
        LoginAttemptService attemptService,
        ClientIpResolver clientIpResolver
    ) {
        this.manager = manager;
        this.redirectService = redirectService;
        this.attemptService = attemptService;
        this.clientIpResolver = clientIpResolver;
    }



    @Operation(summary = "Get current user info")
    @ApiResponse(responseCode = "200", description = "Authenticated")
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    @GetMapping("/me")
    public ResponseEntity<LoginResponse> me(Authentication authentication) {

        if (isAnonymous(authentication))
            return ResponseEntity.status(HttpServletResponse.SC_UNAUTHORIZED).build();

        String role = RoleConstants.extractHighestRole(authentication.getAuthorities());

        return ResponseEntity.ok(new LoginResponse(authentication.getName(), role, "Authenticated"));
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

        // Case: user authenticated → get first role and redirect
        String role = RoleConstants.extractHighestRole(authentication.getAuthorities());
        response.sendRedirect(redirectService.resolveRedirectUrlByRole(role));
    }


    @Operation(summary = "Login with username and password")
    @ApiResponse(responseCode = "200", description = "Login successful")
    @ApiResponse(responseCode = "401", description = "Invalid username or password")
    @ApiResponse(responseCode = "429", description = "Too many attempts")
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
        @Valid @RequestBody LoginRequest loginRequest,
        HttpServletRequest httpRequest
    ) {

        String ip = clientIpResolver.resolve(httpRequest);

        // blocca se IP ha superato i tentativi
        if (attemptService.isIpBlocked(ip))
            return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .body(new LoginResponse(null, null, "Too many login attempts. Try again later."));

        try {
            UsernamePasswordAuthenticationToken token =
                new UsernamePasswordAuthenticationToken(loginRequest.username(), loginRequest.password());

            Authentication authentication = manager.authenticate(token);

            saveSecurityContext(authentication, httpRequest);
            attemptService.onLoginSuccess(ip, loginRequest.username());

            String role = RoleConstants.extractHighestRole(authentication.getAuthorities());
            return ResponseEntity.ok(new LoginResponse(authentication.getName(), role, "Login successful"));

            } catch (InternalAuthenticationServiceException ex) {
                // NUOVO: errore interno (es. DB non raggiungibile in loadUserByUsername).
                // Non è un tentativo fallito: non va contato, altrimenti un'interruzione
                // del database potrebbe bloccare IP e account.
                logger.error("Authentication service failure", ex);
                return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new LoginResponse(null, null, "Service temporarily unavailable."));

            } catch (AuthenticationException ex) {
            /*
             * Tutti i fallimenti di autenticazione — credenziali errate,
             * account bloccato, disabilitato, credenziali scadute —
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
            attemptService.onLoginFailure(ip, loginRequest.username());
            return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(new LoginResponse(null, null, "Invalid username or password."));
        }
    }




    /**
     * PRIVATE METHODS
     */
    private void saveSecurityContext(Authentication authentication, HttpServletRequest request) {
        // protezione da session fixation
        if (request.getSession(false) != null)
            request.changeSessionId();
        // Salva nel SecurityContext
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        // Persisti la sessione HTTP
        request.getSession(true).setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
    }


    private boolean isAnonymous(Authentication authentication) {
        return authentication == null
            || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal());
    }


}


