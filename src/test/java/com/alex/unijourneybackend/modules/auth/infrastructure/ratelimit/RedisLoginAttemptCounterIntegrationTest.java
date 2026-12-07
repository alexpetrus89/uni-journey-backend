package com.alex.unijourneybackend.modules.auth.infrastructure.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/** The Lua script against a real Redis: limit, block, window and concurrency. Requires Docker. */
@Testcontainers
class RedisLoginAttemptCounterIntegrationTest {

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine");

    static {
        // Configured on the field, not via the fluent withExposedPorts(): its return value is
        // a "new" Closeable to the compiler, which then flags the constructed instance as leaked.
        // The @Container extension stops the container after all tests.
        REDIS.addExposedPort(6379);
    }

    private static LettuceConnectionFactory factory;
    private static StringRedisTemplate redis;
    private RedisLoginAttemptCounter counter;

    @BeforeAll
    static void connect() {
        factory = new LettuceConnectionFactory(new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(6379)));
        factory.afterPropertiesSet();
        redis = new StringRedisTemplate(factory);
        redis.afterPropertiesSet();
    }

    @AfterAll
    static void disconnect() {
        factory.destroy();
    }

    @BeforeEach
    void setUp() {
        redis.getRequiredConnectionFactory().getConnection().serverCommands().flushAll();
        counter = new RedisLoginAttemptCounter(redis, new SimpleMeterRegistry());
    }

    @Test
    void theFailureThatReachesTheLimitBlocksTheKeyForTheBlockDuration() {
        counter.recordFailure("ip:1", Duration.ofMinutes(15), 3, Duration.ofMinutes(30));
        counter.recordFailure("ip:1", Duration.ofMinutes(15), 3, Duration.ofMinutes(30));
        assertThat(counter.isBlocked("ip:1")).isFalse();

        counter.recordFailure("ip:1", Duration.ofMinutes(15), 3, Duration.ofMinutes(30));

        assertThat(counter.isBlocked("ip:1")).isTrue();
        assertThat(counter.isBlocked("ip:2")).isFalse();
        assertThat(redis.getExpire("unijourney:login-blocked:ip:1")).isBetween(29L * 60, 30L * 60);
        assertThat(redis.hasKey("unijourney:login-attempts:ip:1")).isFalse();
    }

    @Test
    void failuresOutsideTheWindowStartAgainFromOne() {
        counter.recordFailure("ip:1", Duration.ofMillis(300), 3, Duration.ofMinutes(30));
        counter.recordFailure("ip:1", Duration.ofMillis(300), 3, Duration.ofMinutes(30));
        await().atMost(Duration.ofSeconds(5)).until(() -> !Boolean.TRUE.equals(redis.hasKey("unijourney:login-attempts:ip:1")));
    
        assertThat(counter.recordFailure("ip:1", Duration.ofMillis(300), 3, Duration.ofMinutes(30))).isEqualTo(1);
        assertThat(counter.isBlocked("ip:1")).isFalse();
    }

    @Test
    void theBlockEndsByItself() {
        IntStream.range(0, 3).forEach(i -> counter.recordFailure("ip:1", Duration.ofMinutes(15), 3, Duration.ofMillis(300)));
        assertThat(counter.isBlocked("ip:1")).isTrue();

        await().atMost(Duration.ofSeconds(5)).until(() -> !counter.isBlocked("ip:1"));
    }

    @Test
    void concurrentFailuresAreAllCountedAndEveryKeyExpires() {
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            IntStream.range(0, 40).forEach(i ->
                pool.submit(() -> counter.recordFailure("ip:1", Duration.ofMinutes(15), 1000, Duration.ofMinutes(30))));
        }

        assertThat(redis.opsForValue().get("unijourney:login-attempts:ip:1")).isEqualTo("40");
        assertThat(redis.getExpire("unijourney:login-attempts:ip:1")).isPositive();
    }

    @Test
    void blockedKeysAreFoundByPrefixWithTheirRemainingTime() {
        IntStream.range(0, 3).forEach(i -> counter.recordFailure("ip:10.0.0.1", Duration.ofMinutes(15), 3, Duration.ofMinutes(30)));
        IntStream.range(0, 3).forEach(i -> counter.recordFailure("user:x", Duration.ofMinutes(15), 3, Duration.ofMinutes(30)));
        counter.recordFailure("ip:10.0.0.2", Duration.ofMinutes(15), 3, Duration.ofMinutes(30));

        assertThat(counter.findBlocked("ip:"))
            .singleElement()
            .satisfies(b -> {
                assertThat(b.key()).isEqualTo("ip:10.0.0.1");
                assertThat(b.remaining()).isBetween(Duration.ofMinutes(29), Duration.ofMinutes(30));
            });
    }

    @Test
    void unblockDropsTheBlockAndTheCount() {
        IntStream.range(0, 3).forEach(i -> counter.recordFailure("ip:1", Duration.ofMinutes(15), 3, Duration.ofMinutes(30)));
        counter.recordFailure("ip:2", Duration.ofMinutes(15), 3, Duration.ofMinutes(30));

        assertThat(counter.unblock("ip:1")).isTrue();
        assertThat(counter.isBlocked("ip:1")).isFalse();
        assertThat(counter.unblock("ip:1")).isFalse();

        assertThat(counter.unblock("ip:2")).isFalse();
        assertThat(redis.hasKey("unijourney:login-attempts:ip:2")).isFalse();
    }
}
