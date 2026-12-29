package com.alex.unijourneybackend.modules.auth.application.policy;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param maxLifetime how long after the sign-in a session ends even if it is in use. The idle
 *     timeout is Spring's {@code server.servlet.session.timeout}
 */
@ConfigurationProperties(prefix = "unijourney.security.session")
public record SessionPolicy(@DefaultValue("12h") Duration maxLifetime) {

    public SessionPolicy {
        if (maxLifetime.isNegative() || maxLifetime.isZero())
            throw new IllegalArgumentException("max session lifetime must be positive");
    }
}
