package com.alex.unijourneybackend.auth.application.service;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

@Service
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final int BLOCK_DURATION_MINUTES = 30;

    private final UserRepositoryPort port;
    private final PendingDomainEventsPublisher publisher;

    public LoginAttemptService(UserRepositoryPort port, PendingDomainEventsPublisher publisher) {
        this.port = port;
        this.publisher = publisher;
    }

    // in-memory cache: IP → number of attempts + timestamp
    private final Cache<String, AttemptRecord> attemptCache = Caffeine
        .newBuilder()
        .expireAfterWrite(BLOCK_DURATION_MINUTES, TimeUnit.MINUTES)
        .maximumSize(10_000)
        .build();

    @Transactional
    public void onLoginFailure(String ip, String username) {
        Objects.requireNonNull(username);
        // 1. Increment attempts per IP — atomic: the compute() method on the Caffeine map
        // avoids a race condition between separate get and put operations—crucial
        // precisely for the scenario this code is intended to guard against
        // (concurrent requests from the same IP).
        attemptCache
            .asMap()
            .compute(ip, (key, existing) -> existing == null ? new AttemptRecord(1) : existing.increment());

        // 2. if the username exists, also block the account
        port.findByUsername(username).ifPresent(user -> {
            user.registerFailedLogin();
            port.save(user);
            publisher.publish(user);
        });
    }

    @Transactional
    public void onLoginSuccess(String ip, String username) {
        Objects.requireNonNull(username);
        // 1. reset attempts
        attemptCache.invalidate(ip); // reset IP
        port.findByUsername(username).ifPresent(user -> {
            user.resetLoginAttempts();
            port.save(user);
        });
    }

    public boolean isIpBlocked(String ip) {
        AttemptRecord attRecord = attemptCache.getIfPresent(ip);
        return attRecord != null && attRecord.count() >= MAX_ATTEMPTS;
    }


    record AttemptRecord(int count) {
        AttemptRecord increment() { return new AttemptRecord(count + 1); }
    }


}
