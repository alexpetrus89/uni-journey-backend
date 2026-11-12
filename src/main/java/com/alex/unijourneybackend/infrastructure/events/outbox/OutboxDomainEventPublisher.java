package com.alex.unijourneybackend.infrastructure.events.outbox;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * {@link DomainEventPublisher} adapter that stores events in the transactional outbox.
 * Must join the transaction of the aggregate that raised the events.
 */
@Component
public class OutboxDomainEventPublisher implements DomainEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDomainEventPublisher.class);

    private final OutboxMessageRepository repository;
    private final ObjectMapper mapper;

    @SuppressWarnings("unused")
    OutboxDomainEventPublisher(OutboxMessageRepository repository, ObjectMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(@NonNull List<DomainEvent> events) {
        events.forEach(this::appendToOutbox);
    }

    private void appendToOutbox(DomainEvent event) {

        if (event.eventType().isBlank())
            throw new IllegalArgumentException("eventType must not be blank");

        String payload = serialize(event);
        UUID eventId = generateEventIdUuid(event);

        if (repository.existsByEventId(eventId)) {
            if (log.isDebugEnabled()) {
                log.debug("Duplicate event ignored: type={} key={}", event.eventType(), eventId);
            }
            return;
        }
        repository.save(Objects.requireNonNull(OutboxMessage.create(event.eventType(), payload, eventId)));
    }

    private String serialize(DomainEvent event) {
        try {
            return mapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Event serialization failed: " + event.eventType(), e);
        }
    }

    private static UUID generateEventIdUuid(DomainEvent event) {
        return event.eventId();
    }


}
