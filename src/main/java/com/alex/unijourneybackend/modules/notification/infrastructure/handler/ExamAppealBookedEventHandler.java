package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.domain.event.ExamAppealBookedEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class ExamAppealBookedEventHandler
    extends AbstractNotificationEventHandler<ExamAppealBookedEvent> {

    public ExamAppealBookedEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.exam-appeal-booked";
    }

    @Override
    public String eventType() {
        return ExamAppealBookedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<ExamAppealBookedEvent> eventClass() {
        return ExamAppealBookedEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(ExamAppealBookedEvent event) {
        return event.username();
    }


}