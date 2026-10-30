package com.alex.unijourneybackend.infrastructure.events.kafka;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.infrastructure.events.outbox.ClaimedMessage;
import com.alex.unijourneybackend.infrastructure.events.outbox.OutboxMessageSender;

@Component
public class KafkaOutboxMessageSender implements OutboxMessageSender {

    private final KafkaTemplate<String, String> kafkaTemplate;

    public KafkaOutboxMessageSender(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public CompletableFuture<Void> send(ClaimedMessage message) {
        var producerRecord = new ProducerRecord<>(KafkaTopics.DOMAIN_EVENTS, message.eventKey(), message.payload());
        producerRecord
            .headers()
            .add(KafkaTopics.HEADER_EVENT_TYPE, message.eventType().getBytes(StandardCharsets.UTF_8));

        return kafkaTemplate.send(producerRecord).thenAccept(result -> { });
    }


}
