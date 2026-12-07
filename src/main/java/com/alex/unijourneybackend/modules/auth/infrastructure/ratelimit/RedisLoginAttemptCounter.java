package com.alex.unijourneybackend.modules.auth.infrastructure.ratelimit;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.auth.application.port.out.LoginAttemptCounter;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * Redis-backed counter, shared by all instances behind nginx. One Lua script does the whole
 * update, so concurrent requests can neither lose increments nor leave a key without expiry.
 *
 * <p>Sign-in path fails open: if Redis cannot be reached, {@link #recordFailure} and
 * {@link #isBlocked} log, count {@value #UNAVAILABLE_METRIC} and let the sign-in go on, so a
 * Redis outage does not also lock everybody out. Brute force stays limited meanwhile by the
 * per-account lock (database) and by nginx's {@code limit_req} on the login URL. The admin
 * operations ({@link #findBlocked}, {@link #unblock}) still fail, so the page shows the error.
 */
@Component
public class RedisLoginAttemptCounter implements LoginAttemptCounter {

    private static final String KEY_PREFIX = "unijourney:login-attempts:";
    private static final String BLOCK_PREFIX = "unijourney:login-blocked:";

    /**
     * KEYS[1] attempts, KEYS[2] block; ARGV[1] window ms, ARGV[2] max attempts, ARGV[3] block ms.
     * The window starts at the first failure (PEXPIRE only then); reaching the limit replaces the
     * counter with the block.
     */
    private static final RedisScript<Long> RECORD_FAILURE = RedisScript.of("""
        local attempts = redis.call('INCR', KEYS[1])
        if attempts == 1 then
          redis.call('PEXPIRE', KEYS[1], ARGV[1])
        end
        if attempts >= tonumber(ARGV[2]) then
          redis.call('SET', KEYS[2], '1', 'PX', ARGV[3])
          redis.call('DEL', KEYS[1])
        end
        return attempts
        """, Long.class);

    /** KEYS[1] block, KEYS[2] attempts: drops both, returns 1 if the block existed. */
    private static final RedisScript<Long> UNBLOCK = RedisScript.of("""
        local blocked = redis.call('DEL', KEYS[1])
        redis.call('DEL', KEYS[2])
        return blocked
        """, Long.class);

    /** Keys asked per SCAN round trip: SCAN never blocks Redis the way KEYS would. */
    private static final int SCAN_BATCH = 500;

    static final String UNAVAILABLE_METRIC = "unijourney.login.ip.limit.unavailable";

    private static final Logger log = LoggerFactory.getLogger(RedisLoginAttemptCounter.class);

    private final StringRedisTemplate redis;
    private final Counter recordUnavailable;
    private final Counter checkUnavailable;

    public RedisLoginAttemptCounter(StringRedisTemplate redis, MeterRegistry meters) {
        this.redis = redis;
        this.recordUnavailable = unavailableCounter(meters, "record-failure");
        this.checkUnavailable = unavailableCounter(meters, "is-blocked");
    }

    private static Counter unavailableCounter(MeterRegistry meters, String operation) {
        return Counter.builder(UNAVAILABLE_METRIC)
            .description("Sign-in IP limit skipped because Redis could not be reached")
            .tag("operation", operation)
            .register(meters);
    }

    @Override
    public long recordFailure(String key, Duration window, int maxAttempts, Duration blockFor) {
        try {
            return doRecordFailure(key, window, maxAttempts, blockFor);
        } catch (DataAccessException e) {
            recordUnavailable.increment();
            log.warn("Redis unavailable, failed sign-in not counted for the IP limit: {}", e.getMessage());
            return 0;
        }
    }

    private long doRecordFailure(String key, Duration window, int maxAttempts, Duration blockFor) {
        Long attempts = redis.execute(
            RECORD_FAILURE,
            List.of(KEY_PREFIX + required(key), BLOCK_PREFIX + key),
            String.valueOf(Objects.requireNonNull(window, "window must not be null").toMillis()),
            String.valueOf(maxAttempts),
            String.valueOf(Objects.requireNonNull(blockFor, "blockFor must not be null").toMillis()));
        return attempts == null ? 0 : attempts;
    }

    @Override
    public boolean isBlocked(String key) {
        String blockKey = BLOCK_PREFIX + required(key);
        try {
            return Boolean.TRUE.equals(redis.hasKey(blockKey));
        } catch (DataAccessException e) {
            checkUnavailable.increment();
            log.warn("Redis unavailable, IP limit not checked (fail open): {}", e.getMessage());
            return false;
        }
    }

    @Override
    public List<BlockedKey> findBlocked(String keyPrefix) {
        ScanOptions options = ScanOptions.scanOptions()
            .match(BLOCK_PREFIX + required(keyPrefix) + "*")
            .count(SCAN_BATCH)
            .build();
        List<BlockedKey> blocked = new ArrayList<>();
        try (Cursor<String> keys = redis.scan(options)) {
            keys.forEachRemaining(redisKey -> {
                Long ttl = redis.getExpire(redisKey, TimeUnit.MILLISECONDS);
                // -2: expired between SCAN and PTTL; -1 cannot happen (always SET with PX)
                if (ttl != null && ttl > 0)
                    blocked.add(new BlockedKey(redisKey.substring(BLOCK_PREFIX.length()), Duration.ofMillis(ttl)));
            });
        }
        return blocked;
    }

    @Override
    public boolean unblock(String key) {
        Long removed = redis.execute(UNBLOCK, List.of(BLOCK_PREFIX + required(key), KEY_PREFIX + key));
        return removed != null && removed > 0;
    }

    private static String required(String key) {
        return Objects.requireNonNull(key, "key must not be null");
    }
}
