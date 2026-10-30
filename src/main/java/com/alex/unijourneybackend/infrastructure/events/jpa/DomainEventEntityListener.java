package com.alex.unijourneybackend.infrastructure.events.jpa;


import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.common.events.domain.model.HasDomainEvents;

import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;

@Component
public class DomainEventEntityListener {

    private final ObjectProvider<DomainEventPublisher> publisherProvider;

    public DomainEventEntityListener(ObjectProvider<DomainEventPublisher> publisherProvider) {
        this.publisherProvider = publisherProvider;
    }

    @PostPersist
    @PostUpdate
    @PostRemove
    public void publishPendingEvents(Object entity) {
        if (!(entity instanceof HasDomainEvents aggregate) || aggregate.getDomainEvents().isEmpty()) return;
        publisherProvider.getObject().publish(Objects.requireNonNull(List.copyOf(aggregate.getDomainEvents())));
        aggregate.clearEvents();
    }


}
