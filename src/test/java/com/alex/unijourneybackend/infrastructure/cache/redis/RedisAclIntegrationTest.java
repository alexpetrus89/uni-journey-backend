package com.alex.unijourneybackend.infrastructure.cache.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;

import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisException;
import io.lettuce.core.RedisURI;
import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;

/**
 * The ACL file of docker/redis (users.acl.ctmpl) on a real Redis: each user can do its job and
 * nothing more, and nobody gets in without a password, nor without TLS. Requires Docker.
 */
class RedisAclIntegrationTest {

    private static Network network;
    private static GenericContainer<?> redis;
    private static RedisClient client;

    @BeforeAll
    static void start() {
        network = RedisStack.network("172.29.97");
        redis = RedisStack.node(network, "redis-1", "172.29.97.11", null);
        redis.start();
        client = RedisClient.create();
        client.setOptions(RedisStack.clientOptions());
    }

    @AfterAll
    static void stop() {
        if (client != null) client.shutdown();
        if (redis != null) redis.stop();
        if (network != null) network.close();
    }

    @Test
    void theBackendWorksOnItsOwnKeys() {
        try (StatefulRedisConnection<String, String> connection = connect(RedisStack.BACKEND_USER, RedisStack.BACKEND_PASSWORD)) {
            RedisCommands<String, String> redis = connection.sync();

            assertThat(redis.set("unijourney:acl-test", "ok")).isEqualTo("OK");
            assertThat(redis.get("unijourney:acl-test")).isEqualTo("ok");
            // the sign-in limit and Spring Session run Lua scripts and hashes on their keys
            Long count = redis.eval("return redis.call('INCR', KEYS[1])", ScriptOutputType.INTEGER, "unijourney:acl-count");
            assertThat(count).isEqualTo(1L);
            assertThat(redis.hset("unijourney:session:sessions:acl", "lastAccessedTime", "1")).isTrue();
            assertThat(redis.info("server")).contains("redis_version");
            assertThat(redis.scan()).isNotNull();
        }
    }

    @Test
    void theBackendCannotTouchOtherKeysNorRunDangerousCommands() {
        try (StatefulRedisConnection<String, String> connection = connect(RedisStack.BACKEND_USER, RedisStack.BACKEND_PASSWORD)) {
            RedisCommands<String, String> redis = connection.sync();

            assertThatThrownBy(() -> redis.set("someone-else:key", "x")).hasMessageContaining("NOPERM");
            assertThatThrownBy(redis::flushall).hasMessageContaining("NOPERM");
            assertThatThrownBy(() -> redis.keys("*")).hasMessageContaining("NOPERM");
            assertThatThrownBy(() -> redis.configGet("maxmemory")).hasMessageContaining("NOPERM");
            assertThatThrownBy(() -> redis.aclList()).hasMessageContaining("NOPERM");
        }
    }

    @Test
    void theExporterReadsStatisticsButNoData() {
        try (StatefulRedisConnection<String, String> connection = connect("redis-exporter", RedisStack.EXPORTER_PASSWORD)) {
            RedisCommands<String, String> redis = connection.sync();

            assertThat(redis.info("memory")).contains("used_memory");
            assertThatThrownBy(() -> redis.get("unijourney:acl-test")).hasMessageContaining("NOPERM");
            assertThatThrownBy(() -> redis.set("unijourney:x", "x")).hasMessageContaining("NOPERM");
        }
    }

    @Test
    void nobodyGetsInWithoutAPassword() {
        RedisURI anonymous = RedisURI.builder()
            .withHost(redis.getHost())
            .withPort(redis.getMappedPort(6379))
            .withSsl(true)
            .build();

        assertThatThrownBy(() -> {
            try (StatefulRedisConnection<String, String> connection = client.connect(anonymous)) {
                connection.sync().get("unijourney:acl-test");
            }
        }).hasStackTraceContaining("NOAUTH");
    }

    @Test
    void aClientWithoutTlsIsRefused() {
        // port 0: there is no plain-text listener to fall back to, the TLS port drops the connection
        RedisURI plainText = RedisURI.builder()
            .withHost(redis.getHost())
            .withPort(redis.getMappedPort(6379))
            .withAuthentication(RedisStack.BACKEND_USER, RedisStack.BACKEND_PASSWORD)
            .withTimeout(Duration.ofSeconds(5))
            .build();

        assertThatThrownBy(() -> {
            try (StatefulRedisConnection<String, String> connection = client.connect(plainText)) {
                connection.sync().get("unijourney:acl-test");
            }
        }).isInstanceOf(RedisException.class);
    }

    @Test
    void aServerOutsideTheTrustedCaIsRefused() {
        // the client trusts only the JDK's public CAs: the test CA's certificate does not verify
        RedisClient trustingOthers = RedisClient.create();
        try {
            assertThatThrownBy(() -> trustingOthers.connect(RedisURI.builder()
                    .withHost(redis.getHost())
                    .withPort(redis.getMappedPort(6379))
                    .withAuthentication(RedisStack.BACKEND_USER, RedisStack.BACKEND_PASSWORD)
                    .withSsl(true)
                    .build()).close())
                .hasStackTraceContaining("PKIX path building failed");
        } finally {
            trustingOthers.shutdown();
        }
    }

    @Test
    void aWrongPasswordIsRejected() {
        assertThatThrownBy(() -> connect(RedisStack.BACKEND_USER, "not-the-password").close())
            .hasStackTraceContaining("WRONGPASS");
    }

    private static StatefulRedisConnection<String, String> connect(String user, String password) {
        return client.connect(RedisURI.builder()
            .withHost(redis.getHost())
            .withPort(redis.getMappedPort(6379))
            .withAuthentication(user, password)
            .withSsl(true)
            .build());
    }
}
