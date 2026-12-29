package com.alex.unijourneybackend.modules.auth.infrastructure.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;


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


/** The keys against a real Redis: one per device and account, forgotten after five failures. Requires Docker. */
@Testcontainers
class RedisKnownDevicesIntegrationTest {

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
    private RedisKnownDevices devices;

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
        devices = new RedisKnownDevices(redis);
    }

    @Test
    void aDeviceIsKnownForTheAccountThatSignedInOnly() {
        devices.remember("mario@unijourney.test", "token");

        assertThat(devices.isKnown("Mario@unijourney.test", "token")).isTrue();
        assertThat(devices.isKnown("anna@unijourney.test", "token")).isFalse();
        assertThat(devices.isKnown("mario@unijourney.test", "other")).isFalse();
        assertThat(devices.isKnown("mario@unijourney.test", null)).isFalse();
    }

    @Test
    void theKeyTellsNeitherTheAccountNorTheTokenAndExpires() {
        devices.remember("mario@unijourney.test", "token");

        assertThat(redis.keys("*")).singleElement().satisfies(key -> {
            assertThat(key).startsWith("unijourney:known-device:").doesNotContain("mario").doesNotContain("token");
            assertThat(redis.getExpire(key)).isPositive();
        });
    }

    @Test
    void fiveFailuresInARowMakeItUnknown() {
        devices.remember("mario", "token");
        fail(4);
        devices.remember("mario", "token");   // a sign-in: the count restarts
        fail(4);
        assertThat(devices.isKnown("mario", "token")).isTrue();

        fail(1);

        assertThat(devices.isKnown("mario", "token")).isFalse();
    }

    @Test
    void anUnknownDeviceDoesNotBecomeKnownByFailing() {
        fail(1);

        assertThat(devices.isKnown("mario", "token")).isFalse();
        assertThat(redis.keys("*")).isEmpty();
    }

    private void fail(int times) {
        for (int i = 0; i < times; i++) devices.recordFailure("mario", "token");
    }
}
