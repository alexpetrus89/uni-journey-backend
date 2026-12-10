package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.student.domain.event.StudyPlanUpdatedEvent;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import tools.jackson.databind.ObjectMapper;

@Component
public class StudyPlanUpdatedEventHandler
    extends AbstractNotificationEventHandler<StudyPlanUpdatedEvent> {

    public StudyPlanUpdatedEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.study-plan-updated";
    }

    @Override
    public String eventType() {
        return StudyPlanUpdatedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<StudyPlanUpdatedEvent> eventClass() {
        return StudyPlanUpdatedEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(StudyPlanUpdatedEvent event) {
        return event.username();
    }

    @Override
    protected NotificationContent content(StudyPlanUpdatedEvent event) {
        return NotificationContent.of("study-plan-updated");
    }
}
