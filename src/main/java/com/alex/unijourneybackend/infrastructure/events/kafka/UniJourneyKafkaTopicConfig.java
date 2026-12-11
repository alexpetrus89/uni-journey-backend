package com.alex.unijourneybackend.infrastructure.events.kafka;

import java.util.Objects;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

@Configuration
public class UniJourneyKafkaTopicConfig {

    /** 1 on the single local node, 3 on the cluster (docker/kafka/compose.yaml, start.ps1 -HA). */
    private final int replicas;
    /** With acks=all a write is acknowledged once this many replicas have it: 2 of 3 tolerates one node down. */
    private final int minInsyncReplicas;

    public UniJourneyKafkaTopicConfig(
        @Value("${app.kafka.topics.replication-factor:1}") int replicas,
        @Value("${app.kafka.topics.min-insync-replicas:1}") int minInsyncReplicas
    ) {
        if (replicas < 1 || minInsyncReplicas < 1 || minInsyncReplicas > replicas)
            throw new IllegalArgumentException("Kafka topics: need 1 <= min.insync.replicas (%d) <= replicas (%d)"
                .formatted(minInsyncReplicas, replicas));
        this.replicas = replicas;
        this.minInsyncReplicas = minInsyncReplicas;
    }

    static final int PARTITIONS = 3;
    static final String MIN_INSYNC_REPLICAS = "min.insync.replicas";

    private static final int MAX_RETRIES = 5;
    private static final long INITIAL_BACKOFF_MS = 1_000L;
    private static final double BACKOFF_MULTIPLIER = 2.0;
    private static final long MAX_BACKOFF_MS = 30_000L;

    @Bean
    @SuppressWarnings("unused")
    NewTopic domainEventsTopic() {
        return TopicBuilder
            .name(KafkaTopics.DOMAIN_EVENTS)
            .partitions(PARTITIONS)
            .replicas(replicas)
            .config(MIN_INSYNC_REPLICAS, String.valueOf(minInsyncReplicas))
            .build();
    }

    /** Same partition count as the main topic: the recoverer keeps the original partition number. */
    @Bean
    @SuppressWarnings("unused")
    NewTopic domainEventsDltTopic() {
        return TopicBuilder
            .name(KafkaTopics.DOMAIN_EVENTS_DLT)
            .partitions(PARTITIONS)
            .replicas(replicas)
            .config(MIN_INSYNC_REPLICAS, String.valueOf(minInsyncReplicas))
            .build();
    }

    @Bean
    @SuppressWarnings("unused")
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> template) {
        var recoverer = new DeadLetterPublishingRecoverer(
            Objects.requireNonNull(template),
            (failedRecord, ex) -> new TopicPartition(KafkaTopics.DOMAIN_EVENTS_DLT, failedRecord.partition())
        );

        var backOff = new ExponentialBackOffWithMaxRetries(MAX_RETRIES);
        backOff.setInitialInterval(INITIAL_BACKOFF_MS);
        backOff.setMultiplier(BACKOFF_MULTIPLIER);
        backOff.setMaxInterval(MAX_BACKOFF_MS);

        var handler = new DefaultErrorHandler(recoverer, backOff);
        // a record without event type or id fails the same way at every attempt: straight to the DLT
        handler.addNotRetryableExceptions(MalformedDomainEventException.class);
        return handler;
    }


}
