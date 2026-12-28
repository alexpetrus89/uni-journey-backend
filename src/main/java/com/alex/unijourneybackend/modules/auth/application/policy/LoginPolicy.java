package com.alex.unijourneybackend.modules.auth.application.policy;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param maxAttempts failed sign-ins from one IP within {@code attemptWindow} that block it for
 *     {@code lockDuration}. An account has its own, lower limit: {@code User.MAX_FAILED_LOGIN_ATTEMPTS}
 */
@ConfigurationProperties(prefix = "unijourney.security.login")
public record LoginPolicy(
    @DefaultValue("30")  int maxAttempts,
    @DefaultValue("30m") Duration lockDuration,
    @DefaultValue("15m") Duration attemptWindow,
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