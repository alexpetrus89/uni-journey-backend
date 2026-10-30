package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.notification.infrastructure.delivery.NotificationDeliveryService;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.JsonDomainEventHandler;
import com.alex.unijourneybackend.modules.user.domain.event.UserDeletedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Non persiste una Notification: l'utente è già stato rimosso dal DB,
 * quindi un riferimento FK verso di lui violerebbe l'integrità referenziale.
 * Unico side-effect: email di conferma cancellazione.
 */
@Component
public class UserDeletedEventHandler
    extends JsonDomainEventHandler<UserDeletedEvent> {

    private final NotificationDeliveryService delivery;

    public UserDeletedEventHandler(ObjectMapper mapper, NotificationDeliveryService delivery) {
        super(mapper);
        this.delivery = delivery;
    }

    @Override public String eventType() { return "USER_DELETED"; }
    @Override protected Class<UserDeletedEvent> eventClass() { return UserDeletedEvent.class; }

    @Override
    public void handle(@NonNull DomainEventEnvelope envelope) {
        UserDeletedEvent event = deserialize(envelope);
        delivery.sendWithoutPersisting(event.username(), NotificationChannel.EMAIL, eventType(), event.getPayload());
    }


}