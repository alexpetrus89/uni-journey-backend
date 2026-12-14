package com.alex.unijourneybackend.infrastructure.events.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

/**
 * Real failover of the cluster that start.ps1 -HA runs (docker/kafka/compose.yaml, profile "ha"):
 * three KRaft nodes, the domain-event topic as the backend creates it (replication 3,
 * min.insync.replicas 2) and a producer configured like application.properties (acks=all,
 * idempotence). The leader of a partition is removed: the acknowledged event survives, a new
 * leader is elected and writes go on. The test runs on the host like start.ps1's backend: each node
 * advertises its published port, known only once the container exists, so the nodes wait for it
 * in /tmp/advertised before starting Kafka. Requires Docker; about a minute.
 */
class KafkaClusterFailoverIntegrationTest {

    private static final DockerImageName IMAGE = DockerImageName.parse("apache/kafka:3.8.0");
    private static final int HOST_LISTENER = 29092;
    private static final String VOTERS = "1@kafka-1:9093,2@kafka-2:9093,3@kafka-3:9093";
    private static final String TOPIC = KafkaTopics.DOMAIN_EVENTS;

    private static Network network;
    private static final List<GenericContainer<?>> nodes = new ArrayList<>();
    private static Admin admin;
    private static KafkaProducer<String, String> producer;

    @BeforeAll
    static void startCluster() throws Exception {
        network = Network.newNetwork();
        for (int id = 1; id <= 3; id++) {
            GenericContainer<?> node = node(id);
            node.start();
            nodes.add(node);
        }
        // now the published ports are known: each node advertises its own and starts Kafka
        for (int id = 1; id <= 3; id++) {
            GenericContainer<?> node = nodes.get(id - 1);
            String advertised = "PLAINTEXT://kafka-%d:9092,PLAINTEXT_HOST://%s:%d"
                .formatted(id, node.getHost(), node.getMappedPort(HOST_LISTENER));
            node.copyFileToContainer(Transferable.of(advertised), "/tmp/advertised");
        }

        admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap()));
        await().atMost(Duration.ofSeconds(90)).pollInterval(Duration.ofSeconds(1)).ignoreExceptions()
            .until(() -> admin.describeCluster().nodes().get(5, TimeUnit.SECONDS).size() == 3);

        // the topic exactly as the backend declares it on the cluster
        admin.createTopics(List.of(new UniJourneyKafkaTopicConfig(3, 2).domainEventsTopic())).all().get(30, TimeUnit.SECONDS);
        await().atMost(Duration.ofSeconds(30)).ignoreExceptions()
            .until(() -> describeTopic().partitions().getFirst().isr().size() == 3);

        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap());
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 60_000);
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 10_000);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producer = new KafkaProducer<>(props);
    }

    @AfterAll
    static void stopCluster() {
        if (producer != null) producer.close(Duration.ofSeconds(5));
        if (admin != null) admin.close(Duration.ofSeconds(5));
        for (GenericContainer<?> node : nodes) node.stop();
        if (network != null) network.close();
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

    private static GenericContainer<?> node(int id) {
        GenericContainer<?> node = new GenericContainer<>(IMAGE);
        node.withNetwork(network)
            .withNetworkAliases("kafka-" + id)
            .withExposedPorts(HOST_LISTENER)
            .withEnv(Map.ofEntries(
                Map.entry("CLUSTER_ID", "5L6g3nShT-eMCtK--X86sw"),
                Map.entry("KAFKA_NODE_ID", String.valueOf(id)),
                Map.entry("KAFKA_PROCESS_ROLES", "broker,controller"),
                Map.entry("KAFKA_LISTENERS", "PLAINTEXT://:9092,CONTROLLER://:9093,PLAINTEXT_HOST://:" + HOST_LISTENER),
                Map.entry("KAFKA_LISTENER_SECURITY_PROTOCOL_MAP", "CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT"),
                Map.entry("KAFKA_CONTROLLER_QUORUM_VOTERS", VOTERS),
                Map.entry("KAFKA_CONTROLLER_LISTENER_NAMES", "CONTROLLER"),
                Map.entry("KAFKA_INTER_BROKER_LISTENER_NAME", "PLAINTEXT"),
                Map.entry("KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR", "3"),
                Map.entry("KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR", "3"),
                Map.entry("KAFKA_TRANSACTION_STATE_LOG_MIN_ISR", "2"),
                Map.entry("KAFKA_DEFAULT_REPLICATION_FACTOR", "3"),
                Map.entry("KAFKA_MIN_INSYNC_REPLICAS", "2"),
                Map.entry("KAFKA_UNCLEAN_LEADER_ELECTION_ENABLE", "false"),
                Map.entry("KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS", "0")))
            // the image's own start script, once the advertised listeners are known
            .withCommand("sh", "-c",
                "while [ ! -f /tmp/advertised ]; do sleep 0.2; done; "
                + "export KAFKA_ADVERTISED_LISTENERS=\"$(cat /tmp/advertised)\"; exec /etc/kafka/docker/run")
            .waitingFor(Wait.forSuccessfulCommand("true"));
        return node;   // stopped by stopCluster()
    }

    /** The nodes still running (a stopped container has no published port any more). */
    private static String bootstrap() {
        return nodes.stream()
            .filter(n -> n.isRunning())
            .map(n -> n.getHost() + ":" + n.getMappedPort(HOST_LISTENER))
            .collect(Collectors.joining(","));
    }

    private static TopicDescription describeTopic() throws Exception {
        return admin.describeTopics(List.of(TOPIC)).allTopicNames().get(10, TimeUnit.SECONDS).get(TOPIC);
    }

    private static List<String> readAll(TopicPartition partition) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap());
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        List<String> values = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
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
