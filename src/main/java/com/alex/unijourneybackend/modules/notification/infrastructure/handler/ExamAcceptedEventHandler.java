package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeAcceptedEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import tools.jackson.databind.ObjectMapper;

@Component
public class ExamAcceptedEventHandler
    extends AbstractNotificationEventHandler<ExamOutcomeAcceptedEvent> {

    public ExamAcceptedEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.exam-accepted";
    }

    @Override
    public String eventType() {
        return ExamOutcomeAcceptedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<ExamOutcomeAcceptedEvent> eventClass() {
        return ExamOutcomeAcceptedEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(ExamOutcomeAcceptedEvent event) {
        return event.username();
    }

    @Override
    protected NotificationContent content(ExamOutcomeAcceptedEvent event) {
        return NotificationContent.of("examination-accepted", event.courseName(), event.grade());
    }
}
