package com.alex.unijourneybackend.modules.auth.infrastructure.security.handler;

import java.io.IOException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.auth.application.service.AuthenticationAudit;
import com.alex.unijourneybackend.modules.auth.application.service.RedirectLoginService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.user.FederatedUser;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService.SessionAccount;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * UniJourneyOAuth2AuthenticationSuccessHandler
 * Manage OAuth2 login success behavior.
 *
 * Step by Step: Login con Google o GitHub
 *
 * Google (OIDC) flow:
 * L’utente clicca “Login with Google”.
 * Spring Security reindirizza a Google con OIDC request.
 * Google autentica l’utente e restituisce ID token + user info.
 * OidcUserService.loadUser() viene chiamato.
 * Carica OidcUser da Google.
 * Recupera email → carica UserDetails dal DB.
 * Crea CustomOidcUser (DB + provider).
 * Passa al UniJourneyOAuth2AuthenticationSuccessHandler.
 * Handler:
 * Risolve il FederatedUser.
 * Ricrea Authentication con UserDetails reale.
 * Aggiorna SecurityContext.
 * Redirect basato su ruolo.
 *
 *
 * GitHub (OAuth2) flow:
 * L’utente clicca “Login with GitHub”.
 * Spring Security reindirizza a GitHub con OAuth2 request.
 * GitHub autentica l’utente e restituisce access token + user info.
 * OAuth2UserService.loadUser() viene chiamato.
 * Recupera email dal provider o fallback API.
 * Carica UserDetails dal DB con quell’email.
 * Crea CustomOAuth2User (DB + provider).
 * Passa al UniJourneyOAuth2AuthenticationSuccessHandler.
 * Handler:
 * Risolve il FederatedUser.
 * Ricrea Authentication con UserDetails reale.
 * Aggiorna SecurityContext.
 * Redirect basato su ruolo.
 */
@Component
public class UniJourneyOAuth2AuthenticationSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    // instance variables
    private final RedirectLoginService redirectLoginService;
    private final AuthenticationAudit audit;
    private final AccountSessionService sessions;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    // constructor
    public UniJourneyOAuth2AuthenticationSuccessHandler(
        RedirectLoginService redirectLoginService,
        AuthenticationAudit audit,
        AccountSessionService sessions
    ) {
        this.redirectLoginService = redirectLoginService;
        this.audit = audit;
        this.sessions = sessions;
    }

    @Override
    public void onAuthenticationSuccess(
        HttpServletRequest request,
        HttpServletResponse response,
        Authentication authentication
    ) throws IOException, ServletException {

        if (!(authentication.getPrincipal() instanceof FederatedUser federated)) {
            // unexpected principal: no authentication, return to login
            SecurityContextHolder.clearContext();
            response.sendRedirect(redirectLoginService.resolveRedirectUrlByRole("ROLE_GUEST"));
            return;
        }

        UserDetails userDetails = federated.getUserDetails();

        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
            userDetails,
            null,
            userDetails.getAuthorities()
        );
        // the session lives in Redis: the password hash must not end up there
        authToken.eraseCredentials();

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authToken);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);   // salvataggio esplicito
        sessions.registerSession(authToken, request);   // so that it can be ended later (account closed, password reset)
        audit.signedIn(userDetails.getUsername(), providerOf(authentication), request.getRemoteAddr());

        // one role: its home; several: the frontend asks which role to act with
        SessionAccount account = AccountSessionService.describe(authToken);
        response.sendRedirect(redirectLoginService.resolveRedirectUrl(account.activeRole(), account.roles().size()));

    }

    /** "google" / "github": the registration id of the OAuth2 client used to sign in. */
    private static String providerOf(Authentication authentication) {
        return authentication instanceof OAuth2AuthenticationToken oauth
            ? oauth.getAuthorizedClientRegistrationId()
            : "oauth2";
    }


}

