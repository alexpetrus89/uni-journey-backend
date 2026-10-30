package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.domain.event.ExamOutcomeResolvedEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.delivery.NotificationDeliveryService;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class ExamOutcomeResolvedEventHandler
    extends AbstractNotificationEventHandler<ExamOutcomeResolvedEvent> {

    public ExamOutcomeResolvedEventHandler(
        ObjectMapper mapper,
        NotificationDeliveryService delivery,
        UserRepositoryPort port
    ) {
        super(mapper, delivery, port);
    }

    @Override public String eventType() { return "EXAM_OUTCOME_RESOLVED"; }
    @Override protected Class<ExamOutcomeResolvedEvent> eventClass() { return ExamOutcomeResolvedEvent.class; }
    @Override protected String resolveRecipientUsername(ExamOutcomeResolvedEvent event) { return event.username(); }


}
