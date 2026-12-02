package com.alex.unijourneybackend.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.auth.application.policy.LoginPolicy;
import com.alex.unijourneybackend.auth.application.port.out.LoginAttemptCounter;
import com.alex.unijourneybackend.auth.application.service.LoginAttemptService;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;

class LoginAttemptServiceTest {

    /** In-memory counter with the same semantics as the Redis adapter. */
    static final class InMemoryCounter implements LoginAttemptCounter {
        final Map<String, Long> counts = new HashMap<>();
        Duration lastWindow;

        @Override public long increment(String key, Duration window) {
            lastWindow = window;
            return counts.merge(key, 1L, Long::sum);
        }
        @Override public long current(String key) { return counts.getOrDefault(key, 0L); }
        @Override public void reset(String key) { counts.remove(key); }
    }

    private final InMemoryCounter counter = new InMemoryCounter();
    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        UserRepositoryPort users = mock(UserRepositoryPort.class);
        when(users.findByUsername(anyString())).thenReturn(Optional.empty());
        LoginPolicy policy = new LoginPolicy(3, Duration.ofMinutes(30), Duration.ofMinutes(15), Duration.ofDays(90), 5);
        service = new LoginAttemptService(users, mock(PendingDomainEventsPublisher.class), counter, policy);
    }

    @Test
    void ipIsBlockedAfterMaxAttemptsForTheConfiguredDuration() {
        service.onLoginFailure("10.0.0.1", "nobody");
        service.onLoginFailure("10.0.0.1", "nobody");
        assertThat(service.isIpBlocked("10.0.0.1")).isFalse();

        service.onLoginFailure("10.0.0.1", "nobody");

        assertThat(service.isIpBlocked("10.0.0.1")).isTrue();
        assertThat(service.isIpBlocked("10.0.0.2")).isFalse();
        assertThat(counter.lastWindow).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    void successfulLoginResetsTheIpCounter() {
        service.onLoginFailure("10.0.0.1", "nobody");
        service.onLoginFailure("10.0.0.1", "nobody");

        service.onLoginSuccess("10.0.0.1", "nobody");

        assertThat(counter.current("ip:10.0.0.1")).isZero();
    }
}
