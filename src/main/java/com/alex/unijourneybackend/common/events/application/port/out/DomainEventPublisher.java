package com.alex.unijourneybackend.common.events.application.port.out;


import java.util.List;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

public interface DomainEventPublisher {

    /**
     * Publishes the supplied domain events.
     * The application layer only knows that events must be published;
     * the delivery mechanism is an infrastructure concern.
     * @param events the events to publish
     */
    void publish(List<DomainEvent> events);


}
