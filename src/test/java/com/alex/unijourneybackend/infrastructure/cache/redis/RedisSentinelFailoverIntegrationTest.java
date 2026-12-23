package com.alex.unijourneybackend.infrastructure.cache.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.ssl.SslAutoConfiguration;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.io.support.ResourcePropertySource;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;

import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.resource.ClientResources;
import io.lettuce.core.resource.DefaultClientResources;
import io.lettuce.core.sentinel.api.StatefulRedisSentinelConnection;

/**
 * Real failover with the files of docker/redis: a primary, a replica and three sentinels. The
 * backend's connection (Spring Boot's auto-configuration fed with application-redis-sentinel)
 * keeps working after the primary disappears, against the promoted replica, with the data written
 * before. The test runs on the host, outside the Docker network, exactly like start.ps1's backend:
 * the sentinels answer with the replica's network IP and {@link RedisAddressMapping} turns it into
 * the published port. The primary is removed, not paused: its name leaves Docker's DNS, the case
 * that put hostname-based sentinels in TILT mode. Everything runs over TLS, as in docker/redis:
 * the replica copies the primary, the sentinels watch the nodes and each other, and the backend's
 * client verifies chain and name of every server, the promoted replica included. Requires Docker;
 * about a minute.
 */
class RedisSentinelFailoverIntegrationTest {

    private static final String SUBNET = "172.29.96";

    private static Network network;
    private static GenericContainer<?> redis1;
    private static GenericContainer<?> redis2;
    private static List<GenericContainer<?>> sentinels;
    private static ClientResources clientResources;
    private static ConfigurableApplicationContext backend;
    private static LettuceConnectionFactory connectionFactory;
    private static RedisClient sentinelClient;

    @BeforeAll
    static void startTopology() {
        network = RedisStack.network(SUBNET);
        redis1 = RedisStack.node(network, "redis-1", SUBNET + ".11", null);
        redis1.start();
        redis2 = RedisStack.node(network, "redis-2", SUBNET + ".12", RedisStack.ipOf(redis1));
        redis2.start();
        sentinels = List.of(
            RedisStack.sentinel(network, "sentinel-1", SUBNET + ".21", RedisStack.ipOf(redis1)),
            RedisStack.sentinel(network, "sentinel-2", SUBNET + ".22", RedisStack.ipOf(redis1)),
            RedisStack.sentinel(network, "sentinel-3", SUBNET + ".23", RedisStack.ipOf(redis1)));
        sentinels.forEach(s -> s.start()); // NOSONAR java:S1612

        RedisAddressMapping mapping = RedisAddressMapping.parse(mappingSpec());
        clientResources = DefaultClientResources.builder().socketAddressResolver(mapping.resolver()).build();

        // the sentinels must know each other and the replica before a failover can happen
        sentinelClient = RedisClient.create(clientResources);
        sentinelClient.setOptions(RedisStack.clientOptions());
        await().atMost(Duration.ofSeconds(60)).ignoreExceptions().until(() -> {
            Map<String, String> master = primaryAsSeenBySentinel();
            return "2".equals(master.get("num-other-sentinels")) && "1".equals(master.get("num-slaves"));
        });

        backend = backendContext();
        connectionFactory = backend.getBean(LettuceConnectionFactory.class);
    }

    /**
     * The backend's own Redis connection: Spring Boot's auto-configuration fed with
     * application-redis-sentinel.properties as it is (sentinels, TLS bundle, host verification),
     * plus {@link UniJourneyRedisConnectionConfig} for the address mapping. Only what differs on a
     * developer machine is overridden: where the sentinels and the nodes are published, the
     * passwords Vault would give, and the folder of ca.crt.
     */
    private static ConfigurableApplicationContext backendContext() {
        Path tlsDir;
        try {
            tlsDir = Files.createTempDirectory("redis-tls");
            Files.writeString(tlsDir.resolve("ca.crt"), RedisStack.PKI.caCertificatePem());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, Object> developerMachine = Map.of(
            "REDIS_SENTINEL_NODES", sentinels.stream()
                .map(s -> s.getHost() + ":" + s.getMappedPort(26379)).collect(Collectors.joining(",")),
            "REDIS_SENTINEL_PASSWORD", RedisStack.SENTINEL_PASSWORD,
            "REDIS_ADDRESS_MAPPING", mappingSpec(),
            "TLS_DIR", tlsDir.toString(),
            "spring.data.redis.username", RedisStack.BACKEND_USER,
            "spring.data.redis.password", RedisStack.BACKEND_PASSWORD,
            "spring.data.redis.timeout", "2s");

        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        MutablePropertySources sources = context.getEnvironment().getPropertySources();
        sources.addFirst(new MapPropertySource("developer-machine", developerMachine));
        try {
            sources.addLast(new ResourcePropertySource("classpath:application-redis-sentinel.properties"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        context.register(BackendRedis.class);
        context.refresh();
        return context;
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({ SslAutoConfiguration.class, DataRedisAutoConfiguration.class })
    @Import(UniJourneyRedisConnectionConfig.class)
    static class BackendRedis {}

    /** Each node's announced IP to the port published on the Docker host, as start.ps1's backend sees it. */
    private static String mappingSpec() {
        return RedisStack.ipOf(redis1) + ":6379=" + redis1.getHost() + ":" + redis1.getMappedPort(6379)
            + "," + RedisStack.ipOf(redis2) + ":6379=" + redis2.getHost() + ":" + redis2.getMappedPort(6379);
    }

    @AfterAll
    static void stopTopology() {
        if (backend != null) backend.close();
        if (sentinelClient != null) sentinelClient.shutdown();
        if (clientResources != null) clientResources.shutdown();
        if (sentinels != null) sentinels.forEach(s -> s.stop()); // NOSONAR java:S1612
        if (redis2 != null) redis2.stop();
        if (redis1 != null) redis1.stop();
        if (network != null) network.close();
    }

    @Test
    void theReplicaTakesOverWhenThePrimaryDisappears() {
        StringRedisTemplate redis = new StringRedisTemplate(connectionFactory);
        redis.opsForValue().set("unijourney:failover-test", "written before the failover");
        String redis1Ip = RedisStack.ipOf(redis1), redis2Ip = RedisStack.ipOf(redis2);
        assertThat(primaryAsSeenBySentinel()).containsEntry("ip", redis1Ip);
        // the replica has the value (asynchronous replication: wait for it)
        await().atMost(Duration.ofSeconds(10))
            .until(() -> "written before the failover".equals(readFromReplica("unijourney:failover-test")));

        redis1.stop();

        // down-after-milliseconds (5 s) + agreement + promotion
        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofSeconds(1)).ignoreExceptions()
            .until(() -> redis2Ip.equals(primaryAsSeenBySentinel().get("ip")));
        await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofSeconds(1)).ignoreExceptions()
            .untilAsserted(() -> {
                assertThat(redis.opsForValue().get("unijourney:failover-test")).isEqualTo("written before the failover");
                redis.opsForValue().set("unijourney:failover-test", "written after the failover");
            });
        assertThat(redis.opsForValue().get("unijourney:failover-test")).isEqualTo("written after the failover");
    }

    private static Map<String, String> primaryAsSeenBySentinel() {
        GenericContainer<?> first = sentinels.getFirst();
        RedisURI uri = RedisURI.builder()
            .withHost(first.getHost())
            .withPort(first.getMappedPort(26379))
            .withPassword(RedisStack.SENTINEL_PASSWORD.toCharArray())
            .withSsl(true)
            .build();
        try (StatefulRedisSentinelConnection<String, String> connection = sentinelClient.connectSentinel(uri)) {
            return connection.sync().master(RedisStack.MASTER_NAME);
        }
    }

    private static String readFromReplica(String key) {
        RedisURI uri = RedisURI.builder()
            .withHost(redis2.getHost())
            .withPort(redis2.getMappedPort(6379))
            .withAuthentication(RedisStack.BACKEND_USER, RedisStack.BACKEND_PASSWORD)
            .withSsl(true)
            .build();
        try (StatefulRedisConnection<String, String> connection = sentinelClient.connect(uri)) {
            return connection.sync().get(key);
        }
    }
}
