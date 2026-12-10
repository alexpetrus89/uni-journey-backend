package com.alex.unijourneybackend.infrastructure.events.kafka;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * Reads the dead letter topic, where the error handler puts the domain events that failed every
 * retry. It does not process them: it makes each one visible, with an ERROR log line (event type
 * and id, original partition and offset, the exception) and the counter
 * {@code unijourney.kafka.dead.letters{event_type}}, on which Grafana alerts. The record stays
 * in the topic for inspection and replay (docs/runbooks/alerts.md#kafka-dead-letters).
 *
 * <p>It must never throw: the error handler is shared by every listener, so a failure here
 * would publish the dead letter to the dead letter topic again.
 */
@Component
public class KafkaDeadLetterListener {

    static final String COUNTER = "unijourney.kafka.dead.letters";
    static final String UNKNOWN = "unknown";

    private static final Logger log = LoggerFactory.getLogger(KafkaDeadLetterListener.class);

    private final MeterRegistry registry;

    public KafkaDeadLetterListener(MeterRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
    }

    @KafkaListener(topics = KafkaTopics.DOMAIN_EVENTS_DLT, groupId = KafkaTopics.DOMAIN_EVENTS_DLT_CONSUMER_GROUP)
    public void onDeadLetter(ConsumerRecord<String, String> consumerRecord, Acknowledgment acknowledgment) {
        try {
            String eventType = header(consumerRecord, KafkaTopics.HEADER_EVENT_TYPE);
            registry.counter(COUNTER, "event_type", eventType).increment();
            log.error(
                "Domain event dead-lettered: type={} eventId={} originalPartition={} originalOffset={} exception={}: {}",
                eventType,
                consumerRecord.key(),
                header(consumerRecord, KafkaHeaders.DLT_ORIGINAL_PARTITION),
                header(consumerRecord, KafkaHeaders.DLT_ORIGINAL_OFFSET),
                header(consumerRecord, KafkaHeaders.DLT_EXCEPTION_FQCN),
                header(consumerRecord, KafkaHeaders.DLT_EXCEPTION_MESSAGE));
        } catch (RuntimeException e) {
            log.error("Could not inspect a dead-lettered record at offset {}", consumerRecord.offset(), e);
        } finally {
            acknowledgment.acknowledge();
        }
    }

    /** The header as text; partition and offset are written by the recoverer as 4/8-byte numbers. */
    static String header(ConsumerRecord<?, ?> consumerRecord, String name) {
        Header header = consumerRecord.headers().lastHeader(name);
        if (header == null || header.value() == null || header.value().length == 0)
            return UNKNOWN;
        byte[] value = header.value();
        if (KafkaHeaders.DLT_ORIGINAL_PARTITION.equals(name) && value.length == Integer.BYTES)
            return String.valueOf(ByteBuffer.wrap(value).getInt());
        if (KafkaHeaders.DLT_ORIGINAL_OFFSET.equals(name) && value.length == Long.BYTES)
            return String.valueOf(ByteBuffer.wrap(value).getLong());
        return new String(value, StandardCharsets.UTF_8);
    }


}
