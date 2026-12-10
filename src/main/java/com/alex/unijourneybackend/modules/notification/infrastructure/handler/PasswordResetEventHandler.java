package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.password.domain.event.PasswordResetEvent;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import tools.jackson.databind.ObjectMapper;

@Component
public class PasswordResetEventHandler
    extends AbstractNotificationEventHandler<PasswordResetEvent> {

    public PasswordResetEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.password-reset";
    }

    @Override
    public String eventType() {
        return PasswordResetEvent.EVENT_TYPE;
    }

    @Override
    protected Class<PasswordResetEvent> eventClass() {
        return PasswordResetEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(PasswordResetEvent event) {
        return event.username();
    }

    @Override
    protected NotificationContent content(PasswordResetEvent event) {
        return NotificationContent.of("password-reset");
    }




}

