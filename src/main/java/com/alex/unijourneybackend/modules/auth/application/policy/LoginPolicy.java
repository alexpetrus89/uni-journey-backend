package com.alex.unijourneybackend.modules.auth.application.policy;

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
        if (maxAttempts < 1)
            throw new IllegalArgumentException("max attempts must be >= 1");
        if (passwordHistorySize < 1)
            throw new IllegalArgumentException("password history size must be >= 1");
        if (lockDuration.isNegative() || lockDuration.isZero())
            throw new IllegalArgumentException("lock duration must be positive");
        if (attemptWindow.isNegative() || attemptWindow.isZero())
            throw new IllegalArgumentException("attempt window must be positive");
    }


}