package com.alex.unijourneybackend.infrastructure.cache.redis;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.output.Slf4jLogConsumer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.MountableFile;

/**
 * Redis nodes and sentinels for tests, built from the real files of docker/redis: the Vault
 * templates (rendered here the way the Vault Agent renders them, with test passwords) and the
 * entrypoint scripts.
 */
final class RedisStack {

    static final String IMAGE = "redis:7.4-alpine";
    static final String MASTER_NAME = "unijourney";

    static final String BACKEND_USER = "uni-journey-backend";
    static final String BACKEND_PASSWORD = "backend-test-password";
    static final String SENTINEL_PASSWORD = "sentinel-test-password";
    static final String EXPORTER_PASSWORD = "exporter-test-password";

    /** The two Vault secrets, merged: secret/uni-journey/redis and secret/uni-journey/redis-internal. */
    static final Map<String, String> SECRETS = Map.of(
        "REDIS_USERNAME", BACKEND_USER,
        "REDIS_PASSWORD", BACKEND_PASSWORD,
        "REDIS_SENTINEL_PASSWORD", SENTINEL_PASSWORD,
        "REDIS_REPLICATION_PASSWORD", "replication-test-password",
        "REDIS_SENTINEL_NODE_PASSWORD", "sentinel-node-test-password",
        "REDIS_EXPORTER_PASSWORD", EXPORTER_PASSWORD);

    /** Container output in the test log: what the sentinels decided, and why, is only there. */
    private static final Logger LOG = LoggerFactory.getLogger(RedisStack.class);

    private static final Pattern VALUE = Pattern.compile("\\{\\{\\s*\\.Data\\.data\\.(\\w+)\\s*}}");

    private RedisStack() {}

    /**
     * Renders docker/redis/&lt;file&gt;: the templates keep every action other than a value on a line
     * of its own ({{- with ...}}, {{- end }}, {{- /* comment *}}), which the agent's trimming
     * removes entirely; values are substituted.
     */
    static String render(String file) {
        try {
            String template = Files.readString(Path.of("docker/redis", file));
            String withoutComments = template.replaceAll("(?s)\\{\\{-?\\s*/\\*.*?\\*/\\s*-?}}\\n?", "");
            String withoutBlocks = withoutComments.lines()
                .filter(line -> !line.matches("^\\s*\\{\\{-?\\s*(with secret|end)\\b.*}}\\s*$"))
                .collect(Collectors.joining("\n", "", "\n"));
            return VALUE.matcher(withoutBlocks).replaceAll(match -> Matcher.quoteReplacement(
                Objects.requireNonNull(SECRETS.get(match.group(1)), "no test value for " + match.group(1))));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A node started by node-entrypoint.sh; {@code replicaOf} = the primary's IP, null for a primary. */
    static GenericContainer<?> node(Network network, String name, String replicaOf) {
        GenericContainer<?> node = new GenericContainer<>(IMAGE);
        node.setNetwork(network);
        node.setNetworkAliases(List.of(name));
        node.addExposedPort(6379);
        if (replicaOf != null)
            node.addEnv("REPLICA_OF", replicaOf);
        node.withCopyToContainer(Transferable.of(render("users.acl.ctmpl")), "/config/users.acl");
        node.withCopyToContainer(Transferable.of(render("redis.conf.ctmpl")), "/config/redis.conf");
        node.withCopyToContainer(MountableFile.forHostPath("docker/redis/node-entrypoint.sh"), "/scripts/node-entrypoint.sh");
        node.setCommand("sh", "/scripts/node-entrypoint.sh");
        node.withLogConsumer(new Slf4jLogConsumer(LOG).withPrefix(name));
        node.setWaitStrategy(replicaOf == null
            ? Wait.forLogMessage(".*Ready to accept connections.*", 1)
            : Wait.forLogMessage(".*MASTER <-> REPLICA sync: Finished with success.*", 1));
        return node;
    }

    /** A sentinel started by sentinel-entrypoint.sh, watching the primary at {@code primaryIp}. */
    static GenericContainer<?> sentinel(Network network, String name, String primaryIp) {
        GenericContainer<?> sentinel = new GenericContainer<>(IMAGE);
        sentinel.setNetwork(network);
        sentinel.setNetworkAliases(List.of(name));
        sentinel.addExposedPort(26379);
        sentinel.addEnv("PRIMARY_HOST", primaryIp);
        sentinel.withCopyToContainer(Transferable.of(render("sentinel.conf.ctmpl")), "/config/sentinel.conf");
        sentinel.withCopyToContainer(MountableFile.forHostPath("docker/redis/sentinel-entrypoint.sh"), "/scripts/sentinel-entrypoint.sh");
        sentinel.setCommand("sh", "/scripts/sentinel-entrypoint.sh");
        sentinel.withLogConsumer(new Slf4jLogConsumer(LOG).withPrefix(name));
        sentinel.setWaitStrategy(Wait.forLogMessage(".*\\+monitor master " + MASTER_NAME + ".*", 1));
        return sentinel;
    }

    /** The container's address on the test network: what the sentinels know the nodes by. */
    static String ipOf(GenericContainer<?> container) {
        return container.getContainerInfo().getNetworkSettings().getNetworks().values().iterator().next().getIpAddress();
    }
}
