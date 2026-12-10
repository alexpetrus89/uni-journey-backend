package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealScheduledEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import tools.jackson.databind.ObjectMapper;

@Component
public class ExamAppealEventHandler
    extends AbstractNotificationEventHandler<ExamAppealScheduledEvent> {

    public ExamAppealEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.exam-appeal-scheduled";
    }

    @Override
    public String eventType() {
        return ExamAppealScheduledEvent.EVENT_TYPE;
    }

    @Override
    protected Class<ExamAppealScheduledEvent> eventClass() {
        return ExamAppealScheduledEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(ExamAppealScheduledEvent event) {
        return event.username();
    }

    @Override
    protected NotificationContent content(ExamAppealScheduledEvent event) {
        return NotificationContent.of("exam-appeal-scheduled", event.courseName(), event.date().toString().replace('T', ' '));
    }
}
