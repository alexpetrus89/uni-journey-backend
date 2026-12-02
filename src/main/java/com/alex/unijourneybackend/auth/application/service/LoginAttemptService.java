package com.alex.unijourneybackend.auth.application.service;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.auth.application.policy.LoginPolicy;
import com.alex.unijourneybackend.auth.application.port.out.LoginAttemptCounter;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;

/**
 * Brute-force protection on two levels:
 * <ul>
 *   <li>per IP: shared counter (Redis), blocked after {@code maxAttempts} failed attempts for
 *       {@code lockDuration} since the last attempt;</li>
 *   <li>per account: state persisted on the user ({@code registerFailedLogin}).</li>
 * </ul>
 * Thresholds and duration come from {@code unijourney.security.login.*} ({@link LoginPolicy}).
 */
@Service
public class LoginAttemptService {

    private static final String IP_KEY_PREFIX = "ip:";

    private final UserRepositoryPort port;
    private final PendingDomainEventsPublisher publisher;
    private final LoginAttemptCounter counter;
    private final LoginPolicy policy;

    public LoginAttemptService(
        UserRepositoryPort port,
        PendingDomainEventsPublisher publisher,
        LoginAttemptCounter counter,
        LoginPolicy policy
    ) {
        this.port = port;
        this.publisher = publisher;
        this.counter = counter;
        this.policy = policy;
    }

    @Transactional
    public void onLoginFailure(String ip, String username) {
        Objects.requireNonNull(username);
        // 1. per-IP attempts: atomic INCR on Redis, safe with concurrent requests
        counter.increment(ipKey(ip), policy.lockDuration());

        // 2. if the username exists, count the failure on the account too
        port.findByUsername(username).ifPresent(user -> {
            user.registerFailedLogin();
            port.save(user);
            publisher.publish(user);
        });
    }

    @Transactional
    public void onLoginSuccess(String ip, String username) {
        Objects.requireNonNull(username);
        counter.reset(ipKey(ip));
        port.findByUsername(username).ifPresent(user -> {
            user.resetLoginAttempts();
            port.save(user);
        });
    }

    public boolean isIpBlocked(String ip) {
        return counter.current(ipKey(ip)) >= policy.maxAttempts();
    }

    private static String ipKey(String ip) {
        return IP_KEY_PREFIX + Objects.requireNonNull(ip, "ip must not be null");
    }


}
