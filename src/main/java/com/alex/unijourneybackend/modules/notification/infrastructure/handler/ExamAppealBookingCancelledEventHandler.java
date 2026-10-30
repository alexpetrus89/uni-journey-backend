package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.domain.event.ExamAppealBookingCancelledEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.delivery.NotificationDeliveryService;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class ExamAppealBookingCancelledEventHandler
    extends AbstractNotificationEventHandler<ExamAppealBookingCancelledEvent> {

    public ExamAppealBookingCancelledEventHandler(
        ObjectMapper mapper,
        NotificationDeliveryService delivery,
        UserRepositoryPort port
    ) {
        super(mapper, delivery, port);
    }

    @Override public String eventType() { return "EXAM_APPEAL_BOOKING_CANCELLED"; }
    @Override protected Class<ExamAppealBookingCancelledEvent> eventClass() { return ExamAppealBookingCancelledEvent.class; }
    @Override protected String resolveRecipientUsername(ExamAppealBookingCancelledEvent event) { return event.username(); }

}

