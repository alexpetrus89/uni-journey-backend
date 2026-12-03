package com.alex.unijourneybackend.modules.auth.infrastructure.ratelimit;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.auth.application.port.out.LoginAttemptCounter;

/**
 * Redis-backed counter, shared by all instances behind nginx. One Lua script does the whole
 * update, so concurrent requests can neither lose increments nor leave a key without expiry.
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

    private final StringRedisTemplate redis;

    public RedisLoginAttemptCounter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public long recordFailure(String key, Duration window, int maxAttempts, Duration blockFor) {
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
        return Boolean.TRUE.equals(redis.hasKey(BLOCK_PREFIX + required(key)));
    }

    private static String required(String key) {
        return Objects.requireNonNull(key, "key must not be null");
    }
}
