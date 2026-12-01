package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.infrastructure.delivery.NotificationDeliveryService;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.UserRegisteredEvent;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class UserRegisteredEventHandler
    extends AbstractNotificationEventHandler<UserRegisteredEvent> {

    public UserRegisteredEventHandler(
        ObjectMapper mapper,
        NotificationDeliveryService delivery,
        UserRepositoryPort port
    ) {
        super(mapper, delivery, port);
    }

    @Override public String eventType() { return "USER_REGISTERED"; }
    @Override protected Class<UserRegisteredEvent> eventClass() { return UserRegisteredEvent.class; }
    @Override protected String resolveRecipientUsername(UserRegisteredEvent event) { return event.username(); }

    /** Il neo-iscritto non ha ancora una sessione STOMP: il messaggio WebSocket non arriverebbe a nessuno. */
    @Override protected boolean sendWebSocket() { return false; }


}


