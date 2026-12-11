package com.alex.unijourneybackend.infrastructure.events.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;

/** Replication of the domain-event topics: 1/1 on the single local node, 3/2 on the -HA cluster. */
class UniJourneyKafkaTopicConfigTest {

    @Test
    void singleNode() {
        NewTopic topic = new UniJourneyKafkaTopicConfig(1, 1).domainEventsTopic();

        assertThat(topic.replicationFactor()).isEqualTo((short) 1);
        assertThat(topic.configs()).containsEntry("min.insync.replicas", "1");
    }

    @Test
    void clusterToleratesOneNodeDown() {
        UniJourneyKafkaTopicConfig config = new UniJourneyKafkaTopicConfig(3, 2);

        for (NewTopic topic : new NewTopic[] { config.domainEventsTopic(), config.domainEventsDltTopic() }) {
            assertThat(topic.numPartitions()).isEqualTo(UniJourneyKafkaTopicConfig.PARTITIONS);
            assertThat(topic.replicationFactor()).isEqualTo((short) 3);
            assertThat(topic.configs()).containsEntry("min.insync.replicas", "2");
        }
    }

    @Test
    void refusesMoreInSyncReplicasThanReplicas() {
        assertThatThrownBy(() -> new UniJourneyKafkaTopicConfig(1, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UniJourneyKafkaTopicConfig(0, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
