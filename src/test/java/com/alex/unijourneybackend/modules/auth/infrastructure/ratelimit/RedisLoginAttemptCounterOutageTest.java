package com.alex.unijourneybackend.modules.auth.infrastructure.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/** Redis down: sign-ins go on (fail open) and the outage is counted; admin operations still fail. */
class RedisLoginAttemptCounterOutageTest {

    /** Every Redis call fails, as with the container stopped. */
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class, invocation -> {
        throw new RedisConnectionFailureException("Unable to connect to Redis");
    });
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final RedisLoginAttemptCounter counter = new RedisLoginAttemptCounter(redis, meters);

    @Test
    void anIpIsNotBlockedWhenRedisIsDown() {
        assertThat(counter.isBlocked("ip:10.0.0.7")).isFalse();
        assertThat(unavailable("is-blocked")).isEqualTo(1.0);
    }

    @Test
    void aFailureIsNotCountedWhenRedisIsDown() {
        assertThat(counter.recordFailure("ip:10.0.0.7", Duration.ofMinutes(15), 5, Duration.ofMinutes(30))).isZero();
        assertThat(unavailable("record-failure")).isEqualTo(1.0);
    }

    @Test
    void unblockingStillFailsSoTheAdminSeesTheError() {
        assertThatThrownBy(() -> counter.unblock("ip:10.0.0.7")).isInstanceOf(DataAccessException.class);
    }

    private double unavailable(String operation) {
        return meters.get(RedisLoginAttemptCounter.UNAVAILABLE_METRIC).tag("operation", operation).counter().count();
    }
}
