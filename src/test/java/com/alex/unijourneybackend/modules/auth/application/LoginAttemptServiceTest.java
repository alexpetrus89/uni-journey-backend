package com.alex.unijourneybackend.modules.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.auth.application.policy.LoginPolicy;
import com.alex.unijourneybackend.modules.auth.application.port.out.KnownDevices;
import com.alex.unijourneybackend.modules.auth.application.port.out.LoginAttemptCounter;
import com.alex.unijourneybackend.modules.auth.application.readmodel.BlockedIpView;
import com.alex.unijourneybackend.modules.auth.application.service.LoginAttemptService;
import com.alex.unijourneybackend.modules.user.application.port.out.FailedLoginOutcome;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.AccountLockedEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class LoginAttemptServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");

    /** In-memory counter with the same semantics as the Redis adapter (time is not simulated). */
    static final class InMemoryCounter implements LoginAttemptCounter {
        final Map<String, Long> counts = new HashMap<>();
        final Set<String> blocked = new HashSet<>();
        Duration lastWindow;
        Duration lastBlock;

        @Override public long recordFailure(String key, Duration window, int maxAttempts, Duration blockFor) {
            lastWindow = window;
            lastBlock = blockFor;
            long attempts = counts.merge(key, 1L, (a, b) -> a + b); // NOSONAR java:S1612
            if (attempts >= maxAttempts) {
                blocked.add(key);
                counts.remove(key);
            }
            return attempts;
        }
        @Override public boolean isBlocked(String key) { return blocked.contains(key); }
        @Override public List<BlockedKey> findBlocked(String keyPrefix) {
            return blocked.stream().filter(k -> k.startsWith(keyPrefix))
                .map(k -> new BlockedKey(k, remaining.getOrDefault(k, Duration.ofMinutes(30)))).toList();
        }
        @Override public boolean unblock(String key) {
            counts.remove(key);
            return blocked.remove(key);
        }
        final Map<String, Duration> remaining = new HashMap<>();
    }

    /** In-memory devices: known until the fifth failure in a row. */
    static final class InMemoryDevices implements KnownDevices {
        final Map<String, Integer> failures = new HashMap<>();

        @Override public boolean isKnown(String username, String token) { return failures.containsKey(username + token); }
        @Override public void remember(String username, String token) { failures.put(username + token, 0); }
        @Override public void recordFailure(String username, String token) {
            if (failures.merge(username + token, 1, Integer::sum) >= User.MAX_FAILED_LOGIN_ATTEMPTS) failures.remove(username + token);
        }
    }

    private final InMemoryDevices devices = new InMemoryDevices();
    private final InMemoryCounter counter = new InMemoryCounter();
    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final DomainEventPublisher publisher = mock(DomainEventPublisher.class);
    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        when(users.recordFailedLogin(anyString(), any(), any())).thenReturn(Optional.empty());
        LoginPolicy policy = new LoginPolicy(3, Duration.ofMinutes(30), Duration.ofMinutes(15), 5);
        service = new LoginAttemptService(users, publisher, counter, devices, policy, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void ipIsBlockedAfterMaxAttemptsForTheConfiguredDuration() {
        service.onLoginFailure("10.0.0.1", "nobody", null);
        service.onLoginFailure("10.0.0.1", "nobody", null);
        assertThat(service.isIpBlocked("10.0.0.1")).isFalse();

        service.onLoginFailure("10.0.0.1", "nobody", null);

        assertThat(service.isIpBlocked("10.0.0.1")).isTrue();
        assertThat(service.isIpBlocked("10.0.0.2")).isFalse();
        assertThat(counter.lastWindow).isEqualTo(Duration.ofMinutes(15));
        assertThat(counter.lastBlock).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    void successfulLoginClearsTheAccountCountButNotTheIpOne() {
        service.onLoginFailure("10.0.0.1", "mario", null);

        service.onLoginSuccess("mario", null);

        assertThat(counter.counts).containsEntry("ip:10.0.0.1", 1L);
        verify(users).resetFailedLogins("mario");
    }

    @Test
    void aValidAccountCannotBeUsedToResetTheIpLimit() {
        // the attacker guesses other people's passwords and signs in with their own in between
        service.onLoginFailure("10.0.0.1", "victim1", null);
        service.onLoginFailure("10.0.0.1", "victim2", null);
        service.onLoginSuccess("attacker", null);
        service.onLoginFailure("10.0.0.1", "victim3", null);

        assertThat(service.isIpBlocked("10.0.0.1")).isTrue();
        service.onLoginSuccess("attacker", null);
        assertThat(service.isIpBlocked("10.0.0.1")).isTrue();
    }

    @Test
    void accountFailureIsCountedOnTheStoredUsernameWhateverTheCaseTyped() {
        User mario = account("mario", false);
        when(users.findByUsername("Mario")).thenReturn(Optional.of(mario));

        service.onLoginFailure("10.0.0.1", "Mario", null);

        verify(users).recordFailedLogin(eq("mario"), eq(NOW), any());
        verify(publisher, never()).publish(anyList());
    }

    @Test
    void laterPausesOfTheSameSeriesAreNotToldAgain() {
        User mario = account("mario", false);
        when(users.findByUsername("mario")).thenReturn(Optional.of(mario));
        when(users.recordFailedLogin(eq("mario"), any(), any()))
            .thenReturn(Optional.of(new FailedLoginOutcome(UserId.newId(), "mario", RoleType.STUDENT, 6)));

        service.onLoginFailure("10.0.0.1", "mario", null);

        verify(publisher, never()).publish(anyList());
    }

    @Test
    void thePauseStopsUnknownDevicesNotTheHolders() {
        User mario = account("mario", true);
        when(users.findByUsername("mario")).thenReturn(Optional.of(mario));
        devices.remember("mario", "laptop");

        assertThat(service.isPaused("mario", null)).isTrue();
        assertThat(service.isPaused("mario", "stranger")).isTrue();
        assertThat(service.isPaused("mario", "laptop")).isFalse();
        assertThat(service.isPaused("nobody", null)).isFalse();
    }

    @Test
    void aKnownDeviceHasItsOwnCountAndLosesItsPlaceAfterFiveFailures() {
        User mario = account("mario", true);
        when(users.findByUsername("mario")).thenReturn(Optional.of(mario));
        devices.remember("mario", "laptop");

        for (int i = 0; i < User.MAX_FAILED_LOGIN_ATTEMPTS; i++) service.onLoginFailure("10.0.0.1", "mario", "laptop");

        verify(users, never()).recordFailedLogin(any(), any(), any());
        assertThat(service.isPaused("mario", "laptop")).isTrue();
    }

    @Test
    void theHoldersSignInFromAKnownDeviceDoesNotRestartTheGuessersCount() {
        devices.remember("mario", "laptop");

        service.onLoginSuccess("mario", "laptop");

        verify(users, never()).resetFailedLogins(any());
    }

    private static User account(String username, boolean paused) {
        User user = mock(User.class);
        when(user.getUsername()).thenReturn(username);
        when(user.isLocked()).thenReturn(paused);
        return user;
    }

    @Test
    @SuppressWarnings("unchecked")
    void theHolderIsToldWhenTheFirstPauseStarts() {
        UserId id = UserId.newId();
        User mario = account("mario", false);
        when(users.findByUsername("mario")).thenReturn(Optional.of(mario));
        when(users.recordFailedLogin(eq("mario"), any(), any()))
            .thenReturn(Optional.of(new FailedLoginOutcome(id, "mario", RoleType.STUDENT, User.MAX_FAILED_LOGIN_ATTEMPTS)));

        service.onLoginFailure("10.0.0.1", "mario", null);

        ArgumentCaptor<List<DomainEvent>> events = ArgumentCaptor.forClass(List.class);
        verify(publisher).publish(events.capture());
        assertThat(events.getValue()).singleElement()
            .isInstanceOfSatisfying(AccountLockedEvent.class, e -> {
                assertThat(e.username()).isEqualTo("mario");
                assertThat(e.userId()).isEqualTo(id.toString());
            });
    }

    @Test
    void blockedIpsAreListedWithTheirExpiryTheLongestBlockFirst() {
        counter.blocked.addAll(List.of("ip:10.0.0.1", "ip:10.0.0.2", "other:x"));
        counter.remaining.put("ip:10.0.0.1", Duration.ofMinutes(5));
        counter.remaining.put("ip:10.0.0.2", Duration.ofMinutes(20));

        assertThat(service.blockedIps())
            .extracting((BlockedIpView b) -> b.ip(), (BlockedIpView b) -> b.blockedUntil()) // NOSONAR java:S1612
            .containsExactly(
                tuple("10.0.0.2", NOW.plus(Duration.ofMinutes(20))),
                tuple("10.0.0.1", NOW.plus(Duration.ofMinutes(5))));
    }

    @Test
    void unblockingLiftsTheBlockSoTheIpCanSignInAgain() {
        service.onLoginFailure("10.0.0.1", "nobody", null);
        service.onLoginFailure("10.0.0.1", "nobody", null);
        service.onLoginFailure("10.0.0.1", "nobody", null);
        assertThat(service.isIpBlocked("10.0.0.1")).isTrue();

        assertThat(service.unblockIp("10.0.0.1")).isTrue();

        assertThat(service.isIpBlocked("10.0.0.1")).isFalse();
        assertThat(service.unblockIp("10.0.0.1")).isFalse();
    }
}
