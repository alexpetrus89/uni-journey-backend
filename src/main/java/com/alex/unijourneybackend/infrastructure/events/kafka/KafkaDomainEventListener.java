package com.alex.unijourneybackend.infrastructure.events.kafka;

import java.nio.charset.StandardCharsets;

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
        var envelope = new DomainEventEnvelope(
            extractEventType(consumerRecord), consumerRecord.key(), consumerRecord.value());

        dispatcher.dispatch(envelope);
        acknowledgment.acknowledge();
    }

    private static String extractEventType(ConsumerRecord<String, String> consumerRecord) {
        Header header = consumerRecord.headers().lastHeader(KafkaTopics.HEADER_EVENT_TYPE);
        if (header == null)
            throw new IllegalArgumentException("Missing header '" + KafkaTopics.HEADER_EVENT_TYPE + "'");
        return new String(header.value(), StandardCharsets.UTF_8);
    }


}
