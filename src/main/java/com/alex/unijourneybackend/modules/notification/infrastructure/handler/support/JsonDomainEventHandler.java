package com.alex.unijourneybackend.modules.notification.infrastructure.handler.support;

import org.springframework.lang.NonNull;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.application.port.in.DomainEventHandler;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Base class for handlers that need the envelope payload deserialized into a typed domain event. */
public abstract class JsonDomainEventHandler<E extends DomainEvent> implements DomainEventHandler {

    private final ObjectMapper objectMapper;

    protected JsonDomainEventHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    protected abstract Class<E> eventClass();

    protected final E deserialize(@NonNull DomainEventEnvelope envelope) {
        try {
            return objectMapper.readValue(envelope.payload(), eventClass());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(
                "Failed to deserialize event: type=%s key=%s".formatted(envelope.type(), envelope.key()), e);
        }
    }


}