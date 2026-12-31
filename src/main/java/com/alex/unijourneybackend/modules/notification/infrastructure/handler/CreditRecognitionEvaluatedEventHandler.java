package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionEvaluatedEvent;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;

import tools.jackson.databind.ObjectMapper;

/** Tells the student what became of the credits already earned. */
@Component
public class CreditRecognitionEvaluatedEventHandler extends AbstractNotificationEventHandler<CreditRecognitionEvaluatedEvent> {

    public CreditRecognitionEvaluatedEventHandler(ObjectMapper mapper, CreateNotificationUseCase createNotification, UserRepositoryPort users) {
        super(mapper, createNotification, users);
    }

    @Override
    public String consumerName() {
        return "notification.credit-recognition-evaluated";
    }

    @Override
    public String eventType() {
        return CreditRecognitionEvaluatedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<CreditRecognitionEvaluatedEvent> eventClass() {
        return CreditRecognitionEvaluatedEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(CreditRecognitionEvaluatedEvent event) {
        return event.username();
    }

    @Override
    protected NotificationContent content(CreditRecognitionEvaluatedEvent event) {
        return contentFor(event);
    }

    static NotificationContent contentFor(CreditRecognitionEvaluatedEvent event) {
        return NotificationContent.of("credit-recognition-evaluated." + (event.recognized() ? "recognized" : "rejected"), event.degreeCourse())
            .withDetails(event.note());
    }
}
