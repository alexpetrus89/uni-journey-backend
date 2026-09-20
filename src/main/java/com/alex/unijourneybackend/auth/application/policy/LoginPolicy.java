package com.alex.unijourneybackend.auth.application.policy;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "unijourney.security.login")
public record LoginPolicy(
    @DefaultValue("5")   int maxAttempts,
    @DefaultValue("30m") Duration lockDuration,
    @DefaultValue("15m") Duration attemptWindow,
    @DefaultValue("90d") Duration passwordValidity,
    @DefaultValue("5")   int passwordHistorySize
) {
    public LoginPolicy {
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be >= 1");
        if (passwordHistorySize < 1) throw new IllegalArgumentException("passwordHistorySize must be >= 1");
        if (lockDuration.isNegative() || lockDuration.isZero())
            throw new IllegalArgumentException("lockDuration must be positive");
    }


}