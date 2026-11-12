package com.alex.unijourneybackend.common.application.events;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.common.events.domain.model.HasDomainEvents;

@Component
public class PendingDomainEventsPublisher {

    private final DomainEventPublisher publisher;

    public PendingDomainEventsPublisher(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }

    public void publish(HasDomainEvents aggregate) {
        Objects.requireNonNull(aggregate);

        List<DomainEvent> events = aggregate.getDomainEvents();

        if (events.isEmpty()) return;

        publisher.publish(events);

        // Solo dopo che publish è terminato correttamente.
        aggregate.clearEvents();
    }


}
