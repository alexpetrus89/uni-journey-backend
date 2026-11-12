package com.alex.unijourneybackend.infrastructure.events.dispatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.application.port.in.DomainEventHandler;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventInbox;

@Component
public class DomainEventDispatcher {

    private static final Logger log = LoggerFactory.getLogger(DomainEventDispatcher.class);

    private final Map<String, List<DomainEventHandler>> handlersByType;
    private final DomainEventInbox inbox;

    public DomainEventDispatcher(List<DomainEventHandler> handlers, DomainEventInbox inbox) {

        Objects.requireNonNull(handlers, "handlers must not be null");

        this.inbox = Objects.requireNonNull(inbox, "inbox must not be null");
        this.handlersByType = indexByEventType(handlers);
    }

    public void dispatch(DomainEventEnvelope event) {

        Objects.requireNonNull(event, "event must not be null");

        List<DomainEventHandler> handlers = handlersByType.get(event.type());

        if (handlers == null || handlers.isEmpty())
            throw new IllegalStateException("No handler registered for event type: " + event.type());

        for (DomainEventHandler handler : handlers) {
            boolean processed = inbox.executeOnce(
                event.eventId(),
                handler.consumerName(),
                () -> handler.handle(event)
            );

            if (!processed && log.isDebugEnabled())
                log.debug("Duplicate event ignored: type={} eventId={} consumer={}", event.type(), event.eventId(), handler.consumerName());

        }
    }


    /**
     * Validates every handler, rejects duplicate consumer names
     * and groups the handlers by event type (immutable result).
     */
    private static Map<String, List<DomainEventHandler>> indexByEventType(List<DomainEventHandler> handlers) {

        Set<String> consumerNames = new HashSet<>();
        Map<String, List<DomainEventHandler>> byType = new HashMap<>();

        for (DomainEventHandler handler : handlers) {

            Objects.requireNonNull(handler, "Handler cannot be null");

            validateHandler(handler);

            if (!consumerNames.add(handler.consumerName()))
                throw new IllegalStateException("Duplicate consumer name: " + handler.consumerName());

            byType.computeIfAbsent(handler.eventType(), type -> new ArrayList<>()).add(handler);
        }

        byType.replaceAll((type, list) -> List.copyOf(list));

        return Map.copyOf(byType);
    }


    private static void validateHandler(DomainEventHandler handler) {

        String eventType = Objects.requireNonNull(handler.eventType(), "Handler event type cannot be null");

        String consumerName = Objects.requireNonNull(handler.consumerName(), "Handler consumer name cannot be null");

        if (eventType.isBlank())
            throw new IllegalArgumentException("Handler event type cannot be blank");

        if (consumerName.isBlank())
            throw new IllegalArgumentException("Handler consumer name cannot be blank");
    }


}