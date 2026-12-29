package com.alex.unijourneybackend.modules.auth.infrastructure.security.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class RedisAccountSessionRegistryTest {

    private static final String USERNAME = "mario.rossi@example.com";
    private static final String KEY = RedisAccountSessionRegistry.KEY_PREFIX + USERNAME;

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final SetOperations<String, String> sets = mock(SetOperations.class);
    @SuppressWarnings("unchecked")
    private final SessionRepository<Session> sessions = mock(SessionRepository.class);
    private RedisAccountSessionRegistry registry;

    @BeforeEach
    void setUp() {
        when(redis.opsForSet()).thenReturn(sets);
        registry = new RedisAccountSessionRegistry(redis, sessions);
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive())
            TransactionSynchronizationManager.clearSynchronization();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void registeringASessionAddsItToTheAccountSetWithAnExpiry() {
        registry.register(USERNAME, "s1");

        verify(sets).add(KEY, "s1");
        verify(redis).expire(KEY, RedisAccountSessionRegistry.INDEX_TTL);
    }

    @Test
    void endingTheSessionsDeletesEveryRecordedSessionAndTheSet() {
        when(sets.members(KEY)).thenReturn(Set.of("s1", "s2"));

        registry.endAllSessions(USERNAME);

        verify(sessions).deleteById("s1");
        verify(sessions).deleteById("s2");
        verify(redis).delete(KEY);
    }

    @Test
    void theSessionOfTheRequestBeingServedEndsHereToo() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession own = new MockHttpSession();
        request.setSession(own);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        when(sets.members(KEY)).thenReturn(Set.of("of another device"));
        registry.endAllSessions(USERNAME);
        assertThat(own.isInvalid()).isFalse();

        when(sets.members(KEY)).thenReturn(Set.of(own.getId()));
        registry.endAllSessions(USERNAME);
        assertThat(own.isInvalid()).isTrue();
    }

    @Test
    void insideATransactionTheSessionsEndOnlyAfterTheCommit() {
        when(sets.members(KEY)).thenReturn(Set.of("s1"));
        TransactionSynchronizationManager.initSynchronization();

        registry.endAllSessions(USERNAME);
        verify(sessions, never()).deleteById(anyString());

        TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
        verify(sessions).deleteById("s1");
    }

    @Test
    void aRedisOutageDoesNotBreakTheSignIn() {
        when(sets.add(anyString(), anyString())).thenThrow(new RedisConnectionFailureException("down"));

        assertThatNoException().isThrownBy(() -> registry.register(USERNAME, "s1"));
    }
}
