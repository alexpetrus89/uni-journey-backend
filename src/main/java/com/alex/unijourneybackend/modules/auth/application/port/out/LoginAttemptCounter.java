package com.alex.unijourneybackend.modules.auth.application.port.out;

import java.time.Duration;

/**
 * Failed-login counter per key (e.g. IP), shared by every backend instance. The window is
 * renewed on every failed attempt.
 */
public interface LoginAttemptCounter {

    /** Increments the counter and renews its expiry; returns the new value. */
    long increment(String key, Duration window);

    /** Failed attempts still valid for the key (0 if none or expired). */
    long current(String key);

    void reset(String key);
}
