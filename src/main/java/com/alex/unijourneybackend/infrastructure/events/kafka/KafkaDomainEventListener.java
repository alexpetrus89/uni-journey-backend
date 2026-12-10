package com.alex.unijourneybackend.infrastructure.events.kafka;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.infrastructure.events.dispatch.DomainEventDispatcher;

@Component
public class KafkaDomainEventListener {

    private final DomainEventDispatcher dispatcher;

    public KafkaDomainEventListener(DomainEventDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @KafkaListener(topics = KafkaTopics.DOMAIN_EVENTS, groupId = KafkaTopics.DOMAIN_EVENTS_CONSUMER_GROUP)
    public void onMessage(ConsumerRecord<String, String> consumerRecord, Acknowledgment acknowledgment) {

        Objects.requireNonNull(consumerRecord, "consumerRecord must not be null");
        Objects.requireNonNull(acknowledgment, "acknowledgment must not be null");

        var envelope = new DomainEventEnvelope(
            extractEventType(consumerRecord),
            extractEventId(consumerRecord),
            Objects.requireNonNull(consumerRecord.value(), "Kafka message payload must not be null")
        );

        dispatcher.dispatch(envelope);
        acknowledgment.acknowledge();
    }

    private static String extractEventType(ConsumerRecord<String, String> consumerRecord) {
        Header header = consumerRecord.headers().lastHeader(KafkaTopics.HEADER_EVENT_TYPE);

        if (header == null || header.value() == null || header.value().length == 0)
            throw new MalformedDomainEventException("Missing header '" + KafkaTopics.HEADER_EVENT_TYPE + "'");

        String eventType = new String(header.value(), StandardCharsets.UTF_8);

        if (eventType.isBlank())
            throw new MalformedDomainEventException("Empty event type in Kafka message header");

        return eventType;
    }


    private static UUID extractEventId(ConsumerRecord<String, String> consumerRecord) {
        String key = consumerRecord.key();

        if (key == null || key.isBlank())
            throw new MalformedDomainEventException("Missing Kafka message key (event ID)");

        try {
            return UUID.fromString(key);
        } catch (IllegalArgumentException exception) {
            throw new MalformedDomainEventException("Invalid event ID in Kafka message key: " + key, exception);
        }
    }


}
