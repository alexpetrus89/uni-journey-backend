package com.alex.unijourneybackend.modules.password.infrastructure.handler;

import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.application.port.in.DomainEventHandler;
import com.alex.unijourneybackend.modules.password.application.service.PasswordSetupLinkService;
import com.alex.unijourneybackend.modules.user.domain.event.PasswordResetRequiredEvent;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * An administrator started a password reset: the holder of the account gets the link to choose
 * the new password. Delivered at least once, run once per event (inbox, consumer name below).
 */
@Component
public class PasswordResetRequiredHandler implements DomainEventHandler {

    private final ObjectMapper objectMapper;
    private final PasswordSetupLinkService links;

    public PasswordResetRequiredHandler(ObjectMapper objectMapper, PasswordSetupLinkService links) {
        this.objectMapper = Objects.requireNonNull(objectMapper);
        this.links = Objects.requireNonNull(links);
    }

    @Override
    public String consumerName() {
        return "password.administrator-reset-link";
    }

    @Override
    public String eventType() {
        return PasswordResetRequiredEvent.EVENT_TYPE;
    }

    @Override
    public void handle(DomainEventEnvelope envelope) {
        PasswordResetRequiredEvent event;
        try {
            event = objectMapper.readValue(envelope.payload(), PasswordResetRequiredEvent.class);
        } catch (JacksonException ex) {
            throw new IllegalStateException(
                "Failed to deserialize event: type=%s eventId=%s".formatted(envelope.type(), envelope.eventId()), ex);
        }
        if (event != null)
            links.sendReset(event.username());
    }
}
