package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.domain.event.ExamAppealBookingCancelledEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class ExamAppealBookingCancelledEventHandler
    extends AbstractNotificationEventHandler<ExamAppealBookingCancelledEvent> {

    public ExamAppealBookingCancelledEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.exam-appeal-booking-cancelled";
    }

    @Override
    public String eventType() {
        return ExamAppealBookingCancelledEvent.EVENT_TYPE;
    }

    @Override
    protected Class<ExamAppealBookingCancelledEvent> eventClass() {
        return ExamAppealBookingCancelledEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(ExamAppealBookingCancelledEvent event) {
        return event.username();
    }


}