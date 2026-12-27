package com.alex.unijourneybackend.modules.auth.infrastructure.security.handler;
import java.io.IOException;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.auth.application.service.RedirectLoginService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService.SessionAccount;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * UniJourneyAuthenticationSuccessHandler
 * Manage standard login success behavior.
 */
@Component
public class UniJourneyAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    // instance variable
    private final RedirectLoginService redirectLoginService;
    private final AccountSessionService sessions;

    // constructor
    public UniJourneyAuthenticationSuccessHandler(RedirectLoginService redirectLoginService, AccountSessionService sessions) {
        this.redirectLoginService = redirectLoginService;
        this.sessions = sessions;
    }

    @Override
    public void onAuthenticationSuccess(
        HttpServletRequest request,
        HttpServletResponse response,
        Authentication authentication
    ) throws IOException, ServletException {
        SessionAccount account = sessions.describe(authentication);
        response.sendRedirect(redirectLoginService.resolveRedirectUrl(account.activeRole(), account.roles().size()));

    }


}
