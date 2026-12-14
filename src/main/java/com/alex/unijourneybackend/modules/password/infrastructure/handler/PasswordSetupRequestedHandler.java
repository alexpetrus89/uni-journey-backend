package com.alex.unijourneybackend.modules.password.infrastructure.handler;

import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.application.port.in.DomainEventHandler;
import com.alex.unijourneybackend.modules.password.application.service.PasswordSetupLinkService;
import com.alex.unijourneybackend.modules.user.domain.event.UserRegisteredEvent;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * A new account created by an administrator has no password yet ({@link UserRegisteredEvent}
 * flag): its holder gets the link to choose it. Other registrations are ignored. Delivered at least
 * once, run once per event (inbox, consumer name below).
 */
@Component
public class PasswordSetupRequestedHandler implements DomainEventHandler {

    private final ObjectMapper objectMapper;
    private final PasswordSetupLinkService links;

    public PasswordSetupRequestedHandler(ObjectMapper objectMapper, PasswordSetupLinkService links) {
        this.objectMapper = Objects.requireNonNull(objectMapper);
        this.links = Objects.requireNonNull(links);
    }

    @Override
    public String consumerName() {
        return "password.setup-link";
    }

    @Override
    public String eventType() {
        return UserRegisteredEvent.EVENT_TYPE;
    }

    @Override
    public void handle(DomainEventEnvelope envelope) {
        UserRegisteredEvent event;
        try {
            event = objectMapper.readValue(envelope.payload(), UserRegisteredEvent.class);
        } catch (JacksonException ex) {
            throw new IllegalStateException(
                "Failed to deserialize event: type=%s eventId=%s".formatted(envelope.type(), envelope.eventId()), ex);
        }
        if (event != null && event.requiresPasswordSetup())
            links.send(event.username());
    }
}
