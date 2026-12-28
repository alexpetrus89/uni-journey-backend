package com.alex.unijourneybackend.modules.auth.infrastructure.ratelimit;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.modules.auth.application.port.out.KnownDevices;
import com.alex.unijourneybackend.modules.user.domain.model.User;

/**
 * One Redis key per device and account, whose value is the failures in a row from there. The key
 * holds only a SHA-256: neither the account nor the token can be read from it.
 * <p>
 * Fails closed: with Redis unreachable no device is known, so everybody follows the account's limit.
 */
@Component
public class RedisKnownDevices implements KnownDevices {

    static final String KEY_PREFIX = "unijourney:known-device:";

    /** Counted from the last sign-in. */
    public static final Duration MEMORY = Duration.ofDays(90);

    /** KEYS[1] device, ARGV[1] max failures. A device that is not known must not become so by failing. */
    private static final RedisScript<Long> RECORD_FAILURE = RedisScript.of("""
        if redis.call('EXISTS', KEYS[1]) == 0 then
          return 0
        end
        local failures = redis.call('INCR', KEYS[1])
        if failures >= tonumber(ARGV[1]) then
          redis.call('DEL', KEYS[1])
        end
        return failures
        """, Long.class);

    private static final Logger log = LoggerFactory.getLogger(RedisKnownDevices.class);

    private final StringRedisTemplate redis;

    public RedisKnownDevices(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean isKnown(String username, String deviceToken) {
        if (deviceToken == null) return false;
        try {
            return Boolean.TRUE.equals(redis.hasKey(key(username, deviceToken)));
        } catch (DataAccessException e) {
            log.warn("Redis unavailable, device treated as unknown: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public void remember(String username, String deviceToken) {
        try {
            redis.opsForValue().set(key(username, deviceToken), "0", MEMORY);
        } catch (DataAccessException e) {
            log.warn("Redis unavailable, device not remembered: {}", e.getMessage());
        }
    }

    @Override
    public void recordFailure(String username, String deviceToken) {
        try {
            redis.execute(RECORD_FAILURE, List.of(key(username, deviceToken)), String.valueOf(User.MAX_FAILED_LOGIN_ATTEMPTS));
        } catch (DataAccessException e) {
            log.warn("Redis unavailable, failure of a known device not counted: {}", e.getMessage());
        }
    }

    private static String key(String username, String deviceToken) {
        return KEY_PREFIX + OneTimeTokens.hash(deviceToken + "|" + username.toLowerCase(Locale.ROOT));
    }
}
