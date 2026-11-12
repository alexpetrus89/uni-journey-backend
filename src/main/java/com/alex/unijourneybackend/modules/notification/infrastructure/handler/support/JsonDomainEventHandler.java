
package com.alex.unijourneybackend.modules.notification.infrastructure.handler.support;

import java.util.Objects;

import org.springframework.lang.NonNull;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.application.port.in.DomainEventHandler;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

public abstract class JsonDomainEventHandler<E extends DomainEvent>
    implements DomainEventHandler {

    private final ObjectMapper objectMapper;

    protected JsonDomainEventHandler(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper);
    }

    protected abstract Class<E> eventClass();

    protected final E deserialize(@NonNull DomainEventEnvelope envelope) {

        Objects.requireNonNull(envelope, "Event envelope cannot be null");

        Class<E> targetType = Objects.requireNonNull(eventClass(), "eventClass cannot be null");

        final E event;

        try {
            event = objectMapper.readValue(envelope.payload(), targetType);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize event: type=%s eventId=%s".formatted(envelope.type(), envelope.eventId()), ex);
        }

        if (event == null)
            throw new IllegalStateException("Deserialized event cannot be null: eventId=" + envelope.eventId());

        validateEnvelope(envelope, event);

        return event;
    }

    private void validateEnvelope(DomainEventEnvelope envelope, E event) {

        if (!envelope.eventId().equals(event.eventId()))
            throw new IllegalStateException("Event ID mismatch: envelope=%s payload=%s".formatted(envelope.eventId(), event.eventId()));

        if (!envelope.type().equals(event.eventType()))
            throw new IllegalStateException("Event type mismatch: envelope=%s payload=%s".formatted(envelope.type(), event.eventType()));

        if (!eventType().equals(event.eventType()))
            throw new IllegalStateException("Handler event type mismatch: handler=%s event=%s".formatted(eventType(), event.eventType()));
    }


}
