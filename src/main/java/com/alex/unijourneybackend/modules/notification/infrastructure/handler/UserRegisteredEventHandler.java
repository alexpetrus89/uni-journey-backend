package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.UserRegisteredEvent;
import tools.jackson.databind.ObjectMapper;

@Component
public class UserRegisteredEventHandler
    extends AbstractNotificationEventHandler<UserRegisteredEvent> {

    public UserRegisteredEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.user-registered";
    }

    @Override
    public String eventType() {
        return UserRegisteredEvent.EVENT_TYPE;
    }

    @Override
    protected Class<UserRegisteredEvent> eventClass() {
        return UserRegisteredEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(UserRegisteredEvent event) {
        return event.username();
    }

    @Override
    protected NotificationContent content(UserRegisteredEvent event) {
        // created by an administrator: the password link comes in a separate e-mail (password module)
        return NotificationContent.of(event.requiresPasswordSetup() ? "user-registered.by-administrator" : "user-registered");
    }

    /** Il neo-iscritto non ha ancora una sessione STOMP: il messaggio WebSocket non arriverebbe a nessuno. */
    @Override
    protected boolean sendWebSocket() {
        return false;
    }


}