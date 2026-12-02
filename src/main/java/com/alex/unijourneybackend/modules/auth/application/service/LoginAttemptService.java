package com.alex.unijourneybackend.modules.auth.application.service;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.auth.application.policy.LoginPolicy;
import com.alex.unijourneybackend.modules.auth.application.port.out.LoginAttemptCounter;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.AccountLockedEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;

/**
 * Brute-force protection on two levels:
 * <ul>
 *   <li>per IP: shared counter (Redis), blocked after {@code maxAttempts} failed attempts for
 *       {@code lockDuration} since the last attempt;</li>
 *   <li>per account: counter and lock on the credentials, updated with a single atomic SQL
 *       statement so that concurrent failures neither lose increments nor conflict on the
 *       User version.</li>
 * </ul>
 * Thresholds and duration come from {@code unijourney.security.login.*} ({@link LoginPolicy}).
 */
@Service
public class LoginAttemptService {

    private static final String IP_KEY_PREFIX = "ip:";

    private final UserRepositoryPort port;
    private final DomainEventPublisher publisher;
    private final LoginAttemptCounter counter;
    private final LoginPolicy policy;
    private final Clock clock;

    public LoginAttemptService(
        UserRepositoryPort port,
        DomainEventPublisher publisher,
        LoginAttemptCounter counter,
        LoginPolicy policy,
        Clock clock
    ) {
        this.port = port;
        this.publisher = publisher;
        this.counter = counter;
        this.policy = policy;
        this.clock = clock;
    }

    @Transactional
    public void onLoginFailure(String ip, String username) {
        Objects.requireNonNull(username);
        // 1. per-IP attempts: atomic INCR on Redis, safe with concurrent requests
        counter.increment(ipKey(ip), policy.lockDuration());

        // 2. if the username exists, count the failure on the account too
        port.recordFailedLogin(username, User.MAX_FAILED_LOGIN_ATTEMPTS, clock.instant())
            .filter(outcome -> outcome.newlyLocked())
            .ifPresent(outcome -> publisher.publish(List.<DomainEvent>of(
                AccountLockedEvent.create(outcome.userId().toString(), outcome.username(), outcome.role()))));
    }

    @Transactional
    public void onLoginSuccess(String ip, String username) {
        Objects.requireNonNull(username);
        counter.reset(ipKey(ip));
        port.resetFailedLogins(username);
    }

    public boolean isIpBlocked(String ip) {
        return counter.current(ipKey(ip)) >= policy.maxAttempts();
    }

    private static String ipKey(String ip) {
        return IP_KEY_PREFIX + Objects.requireNonNull(ip, "ip must not be null");
    }


}
