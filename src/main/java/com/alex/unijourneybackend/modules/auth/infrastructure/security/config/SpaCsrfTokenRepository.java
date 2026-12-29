package com.alex.unijourneybackend.modules.auth.infrastructure.security.config;

import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.DefaultCsrfToken;

import com.alex.unijourneybackend.common.application.token.OneTimeTokens;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The CSRF token in a cookie that the SPA reads and sends back as {@code X-XSRF-TOKEN}: 256 random bits,
 * where Spring's own repository makes a UUID, which has 122 (OWASP ASVS 5.0.0, 11.5.1: at least 128).
 */
class SpaCsrfTokenRepository implements CsrfTokenRepository {

    static final String COOKIE = "__Host-XSRF-TOKEN";

    private final CookieCsrfTokenRepository cookies = CookieCsrfTokenRepository.withHttpOnlyFalse();

    SpaCsrfTokenRepository() {
        cookies.setCookieName(COOKIE);
        // Secure always, not only when the request looks secure: the cookie never travels over plain HTTP
        // SameSite=Lax like the session cookie: other sites' requests do not carry it
        cookies.setCookieCustomizer(cookie -> cookie.secure(true).sameSite("Lax"));
    }

    @Override
    public CsrfToken generateToken(HttpServletRequest request) {
        CsrfToken names = cookies.generateToken(request);
        return new DefaultCsrfToken(names.getHeaderName(), names.getParameterName(), OneTimeTokens.newToken());
    }

    @Override
    public void saveToken(CsrfToken token, HttpServletRequest request, HttpServletResponse response) {
        cookies.saveToken(token, request, response);
    }

    @Override
    public CsrfToken loadToken(HttpServletRequest request) {
        return cookies.loadToken(request);
    }
}
