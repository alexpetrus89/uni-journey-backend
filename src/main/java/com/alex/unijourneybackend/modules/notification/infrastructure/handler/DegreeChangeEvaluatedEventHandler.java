package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeEvaluatedEvent;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;

import tools.jackson.databind.ObjectMapper;

/** Tells the student how the request to change degree course ended. */
@Component
public class DegreeChangeEvaluatedEventHandler extends AbstractNotificationEventHandler<DegreeChangeEvaluatedEvent> {

    public DegreeChangeEvaluatedEventHandler(ObjectMapper mapper, CreateNotificationUseCase createNotification, UserRepositoryPort users) {
        super(mapper, createNotification, users);
    }

    @Override
    public String consumerName() {
        return "notification.degree-change-evaluated";
    }

    @Override
    public String eventType() {
        return DegreeChangeEvaluatedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<DegreeChangeEvaluatedEvent> eventClass() {
        return DegreeChangeEvaluatedEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(DegreeChangeEvaluatedEvent event) {
        return event.username();
    }

    @Override
    protected NotificationContent content(DegreeChangeEvaluatedEvent event) {
        return contentFor(event);
    }

    static NotificationContent contentFor(DegreeChangeEvaluatedEvent event) {
        return NotificationContent.of("degree-change-evaluated." + (event.accepted() ? "accepted" : "rejected"), event.destination())
            .withDetails(event.note());
    }
}
