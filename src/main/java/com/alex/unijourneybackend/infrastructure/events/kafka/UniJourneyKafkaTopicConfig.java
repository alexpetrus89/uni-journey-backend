package com.alex.unijourneybackend.infrastructure.events.kafka;

import java.util.Objects;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

@Configuration
public class UniJourneyKafkaTopicConfig {

    private static final int PARTITIONS = 3;
    private static final int REPLICAS = 1;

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
            .replicas(REPLICAS)
            .build();
    }

    /** Same partition count as the main topic: the recoverer keeps the original partition number. */
    @Bean
    @SuppressWarnings("unused")
    NewTopic domainEventsDltTopic() {
        return TopicBuilder
            .name(KafkaTopics.DOMAIN_EVENTS_DLT)
            .partitions(PARTITIONS)
            .replicas(REPLICAS)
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
