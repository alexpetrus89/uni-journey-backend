package com.alex.unijourneybackend.modules.auth.infrastructure.security.session;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

class SessionLifetimeFilterTest {

    private static final Duration MAX = Duration.ofHours(12);

    private final MockHttpSession session = new MockHttpSession();
    private final MockFilterChain chain = new MockFilterChain();

    private void requestAt(Instant now) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        new SessionLifetimeFilter(MAX, Clock.fixed(now, ZoneOffset.UTC)).doFilter(request, new MockHttpServletResponse(), chain);
        assertThat(chain.getRequest()).as("the request goes on").isNotNull();
    }

    private Instant signIn() {
        Instant at = Instant.parse("2026-12-28T08:00:00Z");
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, new SecurityContextImpl());
        session.setAttribute(SessionLifetimeFilter.SIGNED_IN_AT, at.toEpochMilli());
        return at;
    }

    @Test
    void aSessionInUseEndsTwelveHoursAfterTheSignIn() throws Exception {
        requestAt(signIn().plus(MAX));

        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void beforeThatItGoesOn() throws Exception {
        requestAt(signIn().plus(MAX).minusSeconds(1));

        assertThat(session.isInvalid()).isFalse();
    }

    @Test
    void aSessionOpenedBeforeTheRuleCountsFromItsCreation() throws Exception {
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, new SecurityContextImpl());

        requestAt(Instant.ofEpochMilli(session.getCreationTime()).plus(MAX));

        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void aSessionWithoutSignInIsLeftAlone() throws Exception {
        requestAt(Instant.ofEpochMilli(session.getCreationTime()).plus(MAX));

        assertThat(session.isInvalid()).isFalse();
    }
}
