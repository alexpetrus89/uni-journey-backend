package com.alex.unijourneybackend.infrastructure.events.kafka;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.infrastructure.events.outbox.ClaimedMessage;
import com.alex.unijourneybackend.infrastructure.events.outbox.OutboxMessageSender;

@Component
public class KafkaOutboxMessageSender implements OutboxMessageSender {

    static final String TRACEPARENT_HEADER = "traceparent";

    private final KafkaTemplate<String, String> kafkaTemplate;

    public KafkaOutboxMessageSender(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public CompletableFuture<Void> send(ClaimedMessage message) {

        Objects.requireNonNull(message, "message must not be null");

        var producerRecord = new ProducerRecord<>(KafkaTopics.DOMAIN_EVENTS, message.eventId().toString(), message.payload());
        producerRecord
            .headers()
            .add(KafkaTopics.HEADER_EVENT_TYPE, message.eventType().getBytes(StandardCharsets.UTF_8));
        // the listener's observation reads it: consumer spans join the trace that raised the event
        if (message.traceParent() != null)
            producerRecord.headers().add(TRACEPARENT_HEADER, message.traceParent().getBytes(StandardCharsets.UTF_8));

        return kafkaTemplate.send(producerRecord).thenApply(result -> null);
    }


}
