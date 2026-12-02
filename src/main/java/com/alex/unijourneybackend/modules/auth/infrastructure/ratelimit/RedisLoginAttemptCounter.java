package com.alex.unijourneybackend.modules.auth.infrastructure.ratelimit;

import java.time.Duration;
import java.util.Objects;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.auth.application.port.out.LoginAttemptCounter;

/**
 * Redis-backed counter ({@code INCR} + {@code EXPIRE}): unlike an in-memory cache it is shared
 * by all instances, so the per-IP block holds with several backends behind Nginx.
 */
@Component
public class RedisLoginAttemptCounter implements LoginAttemptCounter {

    private static final String KEY_PREFIX = "unijourney:login-attempts:";

    private final StringRedisTemplate redis;

    public RedisLoginAttemptCounter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public long increment(String key, Duration window) {
        String redisKey = redisKey(key);
        Long count = redis.opsForValue().increment(redisKey);
        redis.expire(redisKey, Objects.requireNonNull(window, "window must not be null"));
        return count == null ? 0 : count;
    }

    @Override
    public long current(String key) {
        String value = redis.opsForValue().get(redisKey(key));
        return value == null ? 0 : Long.parseLong(value);
    }

    @Override
    public void reset(String key) {
        redis.delete(redisKey(key));
    }

    private static String redisKey(String key) {
        return KEY_PREFIX + Objects.requireNonNull(key, "key must not be null");
    }


}
