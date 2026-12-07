package com.alex.unijourneybackend.modules.auth.application.port.out;

import java.time.Duration;
import java.util.List;

/**
 * Failed-login counter per key (e.g. an IP), shared by every backend instance.
 * <p>
 * Failures are counted in a fixed window opened by the first one; the failure that reaches the
 * limit turns the key into a block for {@code blockFor}. A successful login does NOT clear it:
 * otherwise whoever owns one valid account could reset the limit at will.
 */
public interface LoginAttemptCounter {

    /**
     * Records a failure atomically.
     *
     * @return the failures counted in the current window (the limit when this one blocked the key)
     */
    long recordFailure(String key, Duration window, int maxAttempts, Duration blockFor);

    /** True while the key is blocked. */
    boolean isBlocked(String key);

    /** The keys starting with {@code keyPrefix} that are blocked now, with the block's remaining time. */
    List<BlockedKey> findBlocked(String keyPrefix);

    /** Lifts the block on the key and clears its failure count; false if it was not blocked. */
    boolean unblock(String key);

    /** A blocked key and how long its block still lasts. */
    record BlockedKey(String key, Duration remaining) {}
}
