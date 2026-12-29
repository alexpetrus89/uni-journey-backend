package com.alex.unijourneybackend.modules.auth.infrastructure.security.session;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Ends a session a fixed time after its sign-in, even if it is in use (OWASP ASVS 5.0, 7.3.2): the
 * idle timeout alone lets a stolen session live as long as somebody keeps using it. The request
 * goes on without a session, so a protected URL answers 401 as after any expiry.
 * <p>
 * Runs before the security context is read. Built by the security configuration, not a bean:
 * Spring Boot would register it a second time, outside the security chain.
 */
public class SessionLifetimeFilter extends OncePerRequestFilter {

    /** Epoch milliseconds of the sign-in: it survives the changes of session id and of role. */
    static final String SIGNED_IN_AT = "unijourney.signed-in-at";

    private static final Logger log = LoggerFactory.getLogger(SessionLifetimeFilter.class);

    private final Duration maxLifetime;
    private final Clock clock;

    public SessionLifetimeFilter(Duration maxLifetime, Clock clock) {
        this.maxLifetime = Objects.requireNonNull(maxLifetime);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session != null && signedIn(session) && !clock.instant().isBefore(signedInAt(session).plus(maxLifetime))) {
            log.info("Session ended {} after its sign-in", maxLifetime);
            session.invalidate();
        }
        chain.doFilter(request, response);
    }

    private static boolean signedIn(HttpSession session) {
        return session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY) != null;
    }

    /** A session opened before this attribute existed counts from its creation. */
    private static Instant signedInAt(HttpSession session) {
        return Instant.ofEpochMilli(session.getAttribute(SIGNED_IN_AT) instanceof Long at ? at : session.getCreationTime());
    }
}
