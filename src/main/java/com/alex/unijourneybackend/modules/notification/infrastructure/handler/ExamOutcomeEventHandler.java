package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.domain.event.ExamOutcomeEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class ExamOutcomeEventHandler
    extends AbstractNotificationEventHandler<ExamOutcomeEvent> {

    public ExamOutcomeEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.exam-outcome";
    }

    @Override
    public String eventType() {
        return ExamOutcomeEvent.EVENT_TYPE;
    }

    @Override
    protected Class<ExamOutcomeEvent> eventClass() {
        return ExamOutcomeEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(ExamOutcomeEvent event) {
        return event.username();
    }


}