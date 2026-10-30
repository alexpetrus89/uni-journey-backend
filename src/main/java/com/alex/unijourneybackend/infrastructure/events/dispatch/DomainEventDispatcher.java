package com.alex.unijourneybackend.infrastructure.events.dispatch;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.application.port.in.DomainEventHandler;

/** Routes an incoming event to every registered handler for its type. Broker-agnostic. */
@Component
public class DomainEventDispatcher {

    private static final Logger log = LoggerFactory.getLogger(DomainEventDispatcher.class);

    private final Map<String, List<DomainEventHandler>> handlersByType;

    public DomainEventDispatcher(List<DomainEventHandler> handlers) {
        this.handlersByType = handlers
            .stream()
            .collect(Collectors.groupingBy(handler -> Objects.requireNonNull(handler.eventType())));
    }

    public void dispatch(DomainEventEnvelope event) {
        List<DomainEventHandler> handlers = handlersByType.getOrDefault(event.type(), List.of());
        if (handlers.isEmpty()) {
            log.debug("No consumer interested in event type={}, skipping", event.type());
            return;
        }
        handlers.forEach(handler -> handler.handle(event));
    }
}
