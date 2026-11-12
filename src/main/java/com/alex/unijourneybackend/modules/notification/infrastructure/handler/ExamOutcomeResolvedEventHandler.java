package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.domain.event.ExamOutcomeResolvedEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class ExamOutcomeResolvedEventHandler
    extends AbstractNotificationEventHandler<ExamOutcomeResolvedEvent> {

    public ExamOutcomeResolvedEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.exam-outcome-resolved";
    }

    @Override
    public String eventType() {
        return ExamOutcomeResolvedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<ExamOutcomeResolvedEvent> eventClass() {
        return ExamOutcomeResolvedEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(ExamOutcomeResolvedEvent event) {
        return event.username();
    }


}