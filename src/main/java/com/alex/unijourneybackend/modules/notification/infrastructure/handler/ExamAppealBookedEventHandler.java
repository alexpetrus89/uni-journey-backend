package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.domain.event.ExamAppealBookedEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.delivery.NotificationDeliveryService;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class ExamAppealBookedEventHandler
    extends AbstractNotificationEventHandler<ExamAppealBookedEvent> {

    public ExamAppealBookedEventHandler(
        ObjectMapper mapper,
        NotificationDeliveryService delivery,
        UserRepositoryPort port
    ) {
        super(mapper, delivery, port);
    }

    @Override public String eventType() { return "EXAM_APPEAL_BOOKED"; }
    @Override protected Class<ExamAppealBookedEvent> eventClass() { return ExamAppealBookedEvent.class; }
    @Override protected String resolveRecipientUsername(ExamAppealBookedEvent event) { return event.username(); }
}
