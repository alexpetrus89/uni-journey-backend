package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import tools.jackson.databind.ObjectMapper;

@Component
public class ExamOutcomeEventHandler
    extends AbstractNotificationEventHandler<ExamOutcomeEvent> {

    public ExamOutcomeEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.exam-outcome";
    }

    @Override
    public String eventType() {
        return ExamOutcomeEvent.EVENT_TYPE;
    }

    @Override
    protected Class<ExamOutcomeEvent> eventClass() {
        return ExamOutcomeEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(ExamOutcomeEvent event) {
        return event.username();
    }

    @Override
    protected NotificationContent content(ExamOutcomeEvent event) {
        return contentFor(event);
    }

    static NotificationContent contentFor(ExamOutcomeEvent event) {
        String date = event.examDate().toString();
        if (!event.present())
            return NotificationContent.of("exam-outcome.absent", event.courseName(), date);
        return NotificationContent.of(
            event.withHonors() ? "exam-outcome.graded-honors" : "exam-outcome.graded",
            event.courseName(), date, event.grade());
    }
}
