package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.password.domain.event.PasswordChangedEvent;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class PasswordChangedEventHandler extends AbstractNotificationEventHandler<PasswordChangedEvent> {

    public PasswordChangedEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.password-changed";
    }

    @Override
    public String eventType() {
        return PasswordChangedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<PasswordChangedEvent> eventClass() {
        return PasswordChangedEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(PasswordChangedEvent event) {
        return event.username();
    }

    @Override
    protected String resolveMessage(PasswordChangedEvent event) {
        return "Your password has been successfully changed.";
    }


}