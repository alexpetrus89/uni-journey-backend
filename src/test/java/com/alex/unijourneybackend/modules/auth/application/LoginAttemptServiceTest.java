package com.alex.unijourneybackend.modules.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.alex.unijourneybackend.modules.auth.application.policy.LoginPolicy;
import com.alex.unijourneybackend.modules.auth.application.port.out.LoginAttemptCounter;
import com.alex.unijourneybackend.modules.auth.application.service.LoginAttemptService;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.user.application.port.out.FailedLoginOutcome;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.AccountLockedEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class LoginAttemptServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");

    /** In-memory counter with the same semantics as the Redis adapter. */
    static final class InMemoryCounter implements LoginAttemptCounter {
        final Map<String, Long> counts = new HashMap<>();
        Duration lastWindow;

        @Override public long increment(String key, Duration window) {
            lastWindow = window;
            return counts.merge(key, 1L, (a, b) -> a + b); // NOSONAR java:S1612
        }
        @Override public long current(String key) { return counts.getOrDefault(key, 0L); }
        @Override public void reset(String key) { counts.remove(key); }
    }

    private final InMemoryCounter counter = new InMemoryCounter();
    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final DomainEventPublisher publisher = mock(DomainEventPublisher.class);
    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        when(users.recordFailedLogin(anyString(), anyInt(), any())).thenReturn(Optional.empty());
        LoginPolicy policy = new LoginPolicy(3, Duration.ofMinutes(30), Duration.ofMinutes(15), Duration.ofDays(90), 5);
        service = new LoginAttemptService(users, publisher, counter, policy, Clock.fixed(NOW, ZoneOffset.UTC));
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
    void successfulLoginResetsBothCounters() {
        service.onLoginFailure("10.0.0.1", "mario");

        service.onLoginSuccess("10.0.0.1", "mario");

        assertThat(counter.current("ip:10.0.0.1")).isZero();
        verify(users).resetFailedLogins("mario");
    }

    @Test
    void accountFailureIsCountedAtomicallyWithTheDomainThreshold() {
        service.onLoginFailure("10.0.0.1", "mario");

        verify(users).recordFailedLogin("mario", User.MAX_FAILED_LOGIN_ATTEMPTS, NOW);
        verify(publisher, never()).publish(anyList());
    }

    @Test
    @SuppressWarnings("unchecked")
    void accountLockedEventIsPublishedOnlyByTheRequestThatLocks() {
        UserId id = UserId.newId();
        when(users.recordFailedLogin(eq("mario"), anyInt(), any()))
            .thenReturn(Optional.of(new FailedLoginOutcome(id, "mario", RoleType.STUDENT, true)));

        service.onLoginFailure("10.0.0.1", "mario");

        ArgumentCaptor<List<DomainEvent>> events = ArgumentCaptor.forClass(List.class);
        verify(publisher).publish(events.capture());
        assertThat(events.getValue()).singleElement()
            .isInstanceOfSatisfying(AccountLockedEvent.class, e -> {
                assertThat(e.username()).isEqualTo("mario");
                assertThat(e.userId()).isEqualTo(id.toString());
            });
    }
}
