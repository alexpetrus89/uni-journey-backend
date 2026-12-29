package com.alex.unijourneybackend.infrastructure.events.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.kafka.clients.CommonClientConfigs;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.acl.AclBindingFilter;
import org.apache.kafka.common.config.SslConfigs;
import org.apache.kafka.common.errors.ClusterAuthorizationException;
import org.apache.kafka.common.errors.SslAuthenticationException;
import org.apache.kafka.common.errors.TopicAuthorizationException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.ssl.SslAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.io.support.ResourcePropertySource;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.ProducerFactory;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import com.alex.unijourneybackend.testsupport.tls.TestPki;

/**
 * Real failover of the cluster that start.ps1 -HA runs (docker/kafka/compose.yaml, profile "ha"):
 * three KRaft nodes, the domain-event topic as the backend creates it (replication 3,
 * min.insync.replicas 2) and a producer configured like the backend (acks=all, idempotence). The
 * leader of a partition is removed: the acknowledged event survives, a new leader is elected and
 * writes go on.
 * <p>
 * Every listener is TLS, as in the Compose file: each node starts through the real
 * docker/kafka/tls-entrypoint.sh, with a certificate from a throwaway CA ({@link TestPki}) and its
 * key readable by root only, as on a Linux host. The backend's clients are built by Spring Boot from
 * application.properties and application-tls.properties as they are (SSL bundle, TLS 1.3, broker
 * name checked against the certificate): only the addresses and the folder of ca.crt differ.
 * <p>
 * The TLS is mutual: the clients have certificates too, and may do only what the real
 * docker/kafka/acls.sh grants to the name in them.
 * <p>
 * The test runs on the host like start.ps1's backend: each node advertises its published port,
 * known only once the container exists, so the nodes wait for it in /tmp/advertised before starting
 * Kafka. Requires Docker; about a minute.
 */
class KafkaClusterFailoverIntegrationTest {

    /** The image of docker/kafka/compose.yaml. */
    private static final DockerImageName IMAGE = DockerImageName.parse("apache/kafka:4.3.2");
    private static final int HOST_LISTENER = 29092;
    private static final String VOTERS = "1@kafka-1:9093,2@kafka-2:9093,3@kafka-3:9093";
    private static final String TOPIC = KafkaTopics.DOMAIN_EVENTS;
    private static final TestPki PKI = new TestPki();

    private static Network network;
    private static final List<GenericContainer<?>> nodes = new ArrayList<>();
    private static ConfigurableApplicationContext backend;
    private static Admin admin;
    private static KafkaProducer<String, String> producer;

    @BeforeAll
    static void startCluster() throws Exception {
        network = Network.newNetwork();
        TestPki.Issued certificate = PKI.issue("kafka", subjectAltNames(),
            KeyPurposeId.id_kp_serverAuth, KeyPurposeId.id_kp_clientAuth);
        for (int id = 1; id <= 3; id++) {
            GenericContainer<?> node = node(id, certificate);
            node.start();
            nodes.add(node);
        }
        // now the published ports are known: each node advertises its own and starts Kafka
        for (int id = 1; id <= 3; id++) {
            GenericContainer<?> node = nodes.get(id - 1);
            String advertised = "INTERNAL://kafka-%d:9092,HOST://%s:%d"
                .formatted(id, node.getHost(), node.getMappedPort(HOST_LISTENER));
            node.copyFileToContainer(Transferable.of(advertised), "/tmp/advertised");
        }

        grantRights();
        backend = backendContext();
        admin = Admin.create(backend.getBean(KafkaAdmin.class).getConfigurationProperties());
        await().atMost(Duration.ofSeconds(90)).pollInterval(Duration.ofSeconds(1)).ignoreExceptions()
            .until(() -> admin.describeCluster().nodes().get(5, TimeUnit.SECONDS).size() == 3);

        // the topic exactly as the backend declares it on the cluster
        admin.createTopics(List.of(new UniJourneyKafkaTopicConfig(3, 2).domainEventsTopic())).all().get(30, TimeUnit.SECONDS);
        await().atMost(Duration.ofSeconds(30)).ignoreExceptions()
            .until(() -> describeTopic().partitions().getFirst().isr().size() == 3);

        ProducerFactory<?, ?> producerFactory = backend.getBean(ProducerFactory.class);
        Map<String, Object> props = new HashMap<>(producerFactory.getConfigurationProperties());
        // shorter than the backend's, so that a failure shows up within the test's waits
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 60_000);
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 10_000);
        producer = new KafkaProducer<>(props, new StringSerializer(), new StringSerializer());
    }

    /** The real docker/kafka/acls.sh, as the one-shot service kafka-acls runs it, once the cluster answers. */
    private static void grantRights() {
        await().atMost(Duration.ofSeconds(120)).pollInterval(Duration.ofSeconds(2)).ignoreExceptions()
            .until(() -> nodes.getFirst().execInContainer("sh", "/scripts/acls.sh").getExitCode() == 0);
    }

    /**
     * The backend's own Kafka clients: Spring Boot's auto-configuration fed with
     * application.properties (producer: acks=all, idempotence) and application-tls.properties (TLS
     * through the "kafka" SSL bundle) as they are. Only what differs on a developer machine is
     * overridden: where the brokers are published and the folder of the certificates.
     */
    private static ConfigurableApplicationContext backendContext() throws IOException {
        Path tlsDir = Files.createTempDirectory("kafka-tls");
        Files.writeString(tlsDir.resolve("ca.crt"), PKI.caCertificatePem());
        // the profile also declares the backend's own HTTPS bundle: it must find its files to load
        TestPki.Issued server = PKI.issue("localhost", List.of("DNS:localhost"));
        Files.writeString(tlsDir.resolve("backend.crt"), server.certificatePem());
        Files.writeString(tlsDir.resolve("backend.key"), server.privateKeyPem());
        TestPki.Issued identity = PKI.issue("kafka-backend", List.of("DNS:uni-journey-backend"), KeyPurposeId.id_kp_clientAuth);
        Files.writeString(tlsDir.resolve("kafka-backend.crt"), identity.certificatePem());
        Files.writeString(tlsDir.resolve("kafka-backend.key"), identity.privateKeyPem());

        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        MutablePropertySources sources = context.getEnvironment().getPropertySources();
        sources.addFirst(new MapPropertySource("developer-machine", Map.of("KAFKA_BOOTSTRAP_SERVERS", bootstrap(), "TLS_DIR", tlsDir.toString())));
        sources.addLast(new ResourcePropertySource("classpath:application-tls.properties"));
        sources.addLast(new ResourcePropertySource("classpath:application.properties"));
        context.register(BackendKafka.class);
        context.refresh();
        return context;
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({ SslAutoConfiguration.class, KafkaAutoConfiguration.class })
    static class BackendKafka {}

    @AfterAll
    static void stopCluster() {
        if (producer != null) producer.close(Duration.ofSeconds(5));
        if (admin != null) admin.close(Duration.ofSeconds(5));
        if (backend != null) backend.close();
        for (GenericContainer<?> node : nodes) node.stop();
        if (network != null) network.close();
    }

    @Test
    void theBackendTalksToTheClusterOverTls() {
        ProducerFactory<?, ?> producerFactory = backend.getBean(ProducerFactory.class);
        Map<String, Object> config = producerFactory.getConfigurationProperties();
        assertThat(config).containsEntry(CommonClientConfigs.SECURITY_PROTOCOL_CONFIG, "SSL");
        assertThat(config.get(SslConfigs.SSL_ENGINE_FACTORY_CLASS_CONFIG)).isNotNull();
    }

    @Test
    void aClientWithoutTlsCannotTalkToTheCluster() {
        try (Admin plain = Admin.create(shortLived(Map.of()))) {
            assertThatThrownBy(() -> plain.describeCluster().nodes().get(30, TimeUnit.SECONDS))
                .hasRootCauseInstanceOf(org.apache.kafka.common.errors.TimeoutException.class);
        }
    }

    /**
     * The other CA has the same name as the real one ("UniJourney test CA"): the chain looks right by
     * name and is refused on the signature, the check that a CA impersonated by name cannot pass.
     */
    @Test
    void aClusterOutsideTheTrustedCaIsRefused() {
        Map<String, Object> otherCa = Map.of(
            CommonClientConfigs.SECURITY_PROTOCOL_CONFIG, "SSL",
            SslConfigs.SSL_TRUSTSTORE_TYPE_CONFIG, "PEM",
            SslConfigs.SSL_TRUSTSTORE_CERTIFICATES_CONFIG, new TestPki().caCertificatePem());
        try (Admin stranger = Admin.create(shortLived(otherCa))) {
            assertThatThrownBy(() -> stranger.describeCluster().nodes().get(30, TimeUnit.SECONDS))
                .hasCauseInstanceOf(SslAuthenticationException.class)
                .hasStackTraceContaining("PKIX path validation failed");
        }
    }

    @Test
    void aClientWithoutACertificateIsRefused() {
        try (Admin nobody = Admin.create(shortLived(trustOnly()))) {
            assertThatThrownBy(() -> nobody.describeCluster().nodes().get(30, TimeUnit.SECONDS))
                .hasCauseInstanceOf(SslAuthenticationException.class);
        }
    }

    /** What proves a server's identity must not double as a client's. */
    @Test
    void aServerCertificateIsNotAClientIdentity() {
        TestPki.Issued server = PKI.issue("kafka-backend", List.of("DNS:localhost"));
        try (Admin impostor = Admin.create(shortLived(identity(server)))) {
            assertThatThrownBy(() -> impostor.describeCluster().nodes().get(30, TimeUnit.SECONDS))
                .hasCauseInstanceOf(SslAuthenticationException.class);
        }
    }

    @Test
    void kafkaUiReadsTheDomainEventsButCannotWriteThem() throws Exception {
        producer.send(new ProducerRecord<>(TOPIC, 1, "event-ui", "seen by Kafka UI")).get(30, TimeUnit.SECONDS);
        Map<String, Object> ui = shortLived(identity(client("kafka-ui")));

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(ui, new StringDeserializer(), new StringDeserializer())) {
            TopicPartition partition = new TopicPartition(TOPIC, 1);
            consumer.assign(List.of(partition));
            consumer.seekToBeginning(List.of(partition));
            List<String> values = new ArrayList<>();
            await().atMost(Duration.ofSeconds(30)).until(() -> {
                for (ConsumerRecord<String, String> rec : consumer.poll(Duration.ofSeconds(1))) values.add(rec.value());
                return values.contains("seen by Kafka UI");
            });
        }
        assertCannotWrite(ui);
        try (Admin uiAdmin = Admin.create(ui)) {
            assertThat(uiAdmin.listTopics().names().get(30, TimeUnit.SECONDS)).contains(TOPIC);
            assertThatThrownBy(() -> uiAdmin.deleteTopics(List.of(TOPIC)).all().get(30, TimeUnit.SECONDS))
                .hasCauseInstanceOf(TopicAuthorizationException.class);
        }
    }

    /** A valid certificate of our CA is not enough: without a rule in acls.sh nothing is allowed. */
    @Test
    void anIdentityWithoutRulesCannotWrite() {
        assertCannotWrite(shortLived(identity(client("vault-client"))));
    }

    /** The backend may use its topics and groups, not administer the cluster. */
    @Test
    void theBackendHasOnlyTheRightsItNeeds() {
        assertThatThrownBy(() -> admin.deleteTopics(List.of(TOPIC)).all().get(30, TimeUnit.SECONDS))
            .hasCauseInstanceOf(TopicAuthorizationException.class);
        assertThatThrownBy(() -> admin.createTopics(List.of(new NewTopic("something-else", 1, (short) 1))).all().get(30, TimeUnit.SECONDS))
            .hasCauseInstanceOf(TopicAuthorizationException.class);
        assertThatThrownBy(() -> admin.describeAcls(AclBindingFilter.ANY).values().get(30, TimeUnit.SECONDS))
            .hasCauseInstanceOf(ClusterAuthorizationException.class);
    }

    /** Group membership is a right of its own: the listeners join the group of application.properties. */
    @Test
    void theBackendConsumesWithItsOwnGroup() throws Exception {
        producer.send(new ProducerRecord<>(TOPIC, 2, "event-group", "for the listener")).get(30, TimeUnit.SECONDS);
        ConsumerFactory<?, ?> consumerFactory = backend.getBean(ConsumerFactory.class);
        Map<String, Object> props = new HashMap<>(consumerFactory.getConfigurationProperties());
        List<String> values = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(TOPIC));
            await().atMost(Duration.ofSeconds(60)).until(() -> {
                for (ConsumerRecord<String, String> rec : consumer.poll(Duration.ofSeconds(1))) values.add(rec.value());
                return values.contains("for the listener");
            });
            consumer.commitSync();
        }
    }

    private static void assertCannotWrite(Map<String, Object> client) {
        Map<String, Object> config = new HashMap<>(client);
        // an idempotent producer is refused earlier, when it asks for its id: this checks the topic's own rule
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, false);
        try (KafkaProducer<String, String> writer = new KafkaProducer<>(config, new StringSerializer(), new StringSerializer())) {
            assertThatThrownBy(() -> writer.send(new ProducerRecord<>(TOPIC, "forged", "forged")).get(30, TimeUnit.SECONDS))
                .hasStackTraceContaining(TopicAuthorizationException.class.getName());
        }
    }

    private static TestPki.Issued client(String commonName) {
        return PKI.issue(commonName, List.of("DNS:" + commonName), KeyPurposeId.id_kp_clientAuth);
    }

    private static Map<String, Object> trustOnly() {
        return Map.of(
            CommonClientConfigs.SECURITY_PROTOCOL_CONFIG, "SSL",
            SslConfigs.SSL_TRUSTSTORE_TYPE_CONFIG, "PEM",
            SslConfigs.SSL_TRUSTSTORE_CERTIFICATES_CONFIG, PKI.caCertificatePem());
    }

    private static Map<String, Object> identity(TestPki.Issued certificate) {
        Map<String, Object> config = new HashMap<>(trustOnly());
        config.put(SslConfigs.SSL_KEYSTORE_TYPE_CONFIG, "PEM");
        config.put(SslConfigs.SSL_KEYSTORE_CERTIFICATE_CHAIN_CONFIG, certificate.certificatePem());
        config.put(SslConfigs.SSL_KEYSTORE_KEY_CONFIG, certificate.privateKeyPem());
        return config;
    }

    @Test
    void writesSurviveTheLossOfThePartitionLeader() throws Exception {
        TopicPartition partition = new TopicPartition(TOPIC, 0);
        producer.send(new ProducerRecord<>(TOPIC, 0, "event-1", "written before the failover")).get(30, TimeUnit.SECONDS);
        assertThat(describeTopic().partitions().getFirst().isr()).hasSize(3);

        int leader = describeTopic().partitions().getFirst().leader().id();
        nodes.get(leader - 1).stop();

        // a surviving replica becomes leader; with 2 of 3 in sync, acks=all writes are accepted again
        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofSeconds(1)).ignoreExceptions()
            .until(() -> {
                var info = describeTopic().partitions().getFirst();
                return info.leader() != null && info.leader().id() != leader;
            });
        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofSeconds(2)).ignoreExceptions()
            .untilAsserted(() -> producer.send(
                new ProducerRecord<>(TOPIC, 0, "event-2", "written after the failover")).get(10, TimeUnit.SECONDS));

        assertThat(readAll(partition)).contains("written before the failover", "written after the failover");
    }

    /**
     * A node as docker/kafka/compose.yaml defines it: TLS on every listener (listener names not
     * called "SSL", PEM key store built by tls-entrypoint.sh on a tmpfs), started as root so that
     * the entrypoint can read a key readable by root only, then run as appuser.
     */
    private static GenericContainer<?> node(int id, TestPki.Issued certificate) {
        GenericContainer<?> node = new GenericContainer<>(IMAGE);
        node.withNetwork(network)
            .withNetworkAliases("kafka-" + id)
            .withExposedPorts(HOST_LISTENER)
            .withCreateContainerCmdModifier(cmd -> cmd.withUser("root"))
            .withTmpFs(Map.of("/run/kafka-tls", "uid=1000,gid=1000,mode=0700"))
            .withCopyToContainer(Transferable.of(certificate.certificatePem()), "/tls/tls.crt")
            .withCopyToContainer(Transferable.of(certificate.privateKeyPem().getBytes(StandardCharsets.US_ASCII), 0600), "/tls/tls.key")
            .withCopyToContainer(Transferable.of(PKI.caCertificatePem()), "/tls/ca.crt")
            .withCopyToContainer(MountableFile.forHostPath("docker/kafka/tls-entrypoint.sh"), "/scripts/tls-entrypoint.sh")
            .withCopyToContainer(MountableFile.forHostPath("docker/kafka/acls.sh"), "/scripts/acls.sh")
            .withCopyToContainer(MountableFile.forHostPath("docker/kafka/client-ssl.properties"), "/etc/kafka/client-ssl.properties")
            .withEnv(Map.ofEntries(
                Map.entry("CLUSTER_ID", "5L6g3nShT-eMCtK--X86sw"),
                Map.entry("KAFKA_NODE_ID", String.valueOf(id)),
                Map.entry("KAFKA_PROCESS_ROLES", "broker,controller"),
                Map.entry("KAFKA_LISTENERS", "INTERNAL://:9092,CONTROLLER://:9093,HOST://:" + HOST_LISTENER),
                Map.entry("KAFKA_LISTENER_SECURITY_PROTOCOL_MAP", "CONTROLLER:SSL,INTERNAL:SSL,HOST:SSL"),
                Map.entry("KAFKA_CONTROLLER_QUORUM_VOTERS", VOTERS),
                Map.entry("KAFKA_CONTROLLER_LISTENER_NAMES", "CONTROLLER"),
                Map.entry("KAFKA_INTER_BROKER_LISTENER_NAME", "INTERNAL"),
                Map.entry("KAFKA_SSL_KEYSTORE_TYPE", "PEM"),
                Map.entry("KAFKA_SSL_KEYSTORE_LOCATION", "/run/kafka-tls/keystore.pem"),
                Map.entry("KAFKA_SSL_TRUSTSTORE_TYPE", "PEM"),
                Map.entry("KAFKA_SSL_TRUSTSTORE_LOCATION", "/tls/ca.crt"),
                Map.entry("KAFKA_SSL_CLIENT_AUTH", "required"),
                Map.entry("KAFKA_AUTHORIZER_CLASS_NAME", "org.apache.kafka.metadata.authorizer.StandardAuthorizer"),
                Map.entry("KAFKA_SUPER_USERS", "User:CN=kafka"),
                Map.entry("KAFKA_ALLOW_EVERYONE_IF_NO_ACL_FOUND", "false"),
                Map.entry("KAFKA_SSL_PROTOCOL", "TLSv1.3"),
                Map.entry("KAFKA_SSL_ENABLED_PROTOCOLS", "TLSv1.3"),
                Map.entry("KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR", "3"),
                Map.entry("KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR", "3"),
                Map.entry("KAFKA_TRANSACTION_STATE_LOG_MIN_ISR", "2"),
                Map.entry("KAFKA_DEFAULT_REPLICATION_FACTOR", "3"),
                Map.entry("KAFKA_MIN_INSYNC_REPLICAS", "2"),
                Map.entry("KAFKA_UNCLEAN_LEADER_ELECTION_ENABLE", "false"),
                Map.entry("KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS", "0")))
            // the real entrypoint, once the advertised listeners are known
            .withCommand("sh", "-c",
                "while [ ! -f /tmp/advertised ]; do sleep 0.2; done; "
                + "export KAFKA_ADVERTISED_LISTENERS=\"$(cat /tmp/advertised)\"; exec sh /scripts/tls-entrypoint.sh")
            .waitingFor(Wait.forSuccessfulCommand("true"));
        return node;   // stopped by stopCluster()
    }

    /** One certificate for every node, as in docker/tls: the nodes' names, localhost and the Docker host. */
    private static List<String> subjectAltNames() {
        String dockerHost = DockerClientFactory.instance().dockerHostIpAddress();
        return Stream.of("DNS:kafka-1", "DNS:kafka-2", "DNS:kafka-3", "DNS:localhost", "IP:127.0.0.1",
                (dockerHost.matches("[0-9.]+") ? "IP:" : "DNS:") + dockerHost)
            .distinct().toList();
    }

    /** The nodes still running (a stopped container has no published port any more). */
    private static String bootstrap() {
        return nodes.stream()
            .filter(n -> n.isRunning())
            .map(n -> n.getHost() + ":" + n.getMappedPort(HOST_LISTENER))
            .collect(Collectors.joining(","));
    }

    /** An admin client that gives up quickly: for the clients that are meant to fail. */
    private static Map<String, Object> shortLived(Map<String, Object> security) {
        Map<String, Object> config = new HashMap<>(security);
        config.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap());
        config.put(AdminClientConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, 10_000);
        config.put(AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, 5_000);
        return config;
    }

    private static TopicDescription describeTopic() throws Exception {
        return admin.describeTopics(List.of(TOPIC)).allTopicNames().get(10, TimeUnit.SECONDS).get(TOPIC);
    }

    private static List<String> readAll(TopicPartition partition) {
        ConsumerFactory<?, ?> consumerFactory = backend.getBean(ConsumerFactory.class);
        Map<String, Object> props = new HashMap<>(consumerFactory.getConfigurationProperties());
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap());
        List<String> values = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props, new StringDeserializer(), new StringDeserializer())) {
            consumer.assign(List.of(partition));
            consumer.seekToBeginning(List.of(partition));
            await().atMost(Duration.ofSeconds(30)).until(() -> {
                for (ConsumerRecord<String, String> rec : consumer.poll(Duration.ofSeconds(1))) values.add(rec.value());
                return values.size() >= 2;
            });
        }
        return values;
    }
}
