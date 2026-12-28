package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import java.util.List;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.examination_appeal.application.support.AppealAudience;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealScheduledEvent;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractMultiRecipientNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;

import tools.jackson.databind.ObjectMapper;

/** Tells a new appeal to every student who can book it. */
@Component
public class ExamAppealEventHandler extends AbstractMultiRecipientNotificationEventHandler<ExamAppealScheduledEvent> {

    private final AppealAudience audience;
    private final UserRepositoryPort users;

    public ExamAppealEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        AppealAudience audience,
        UserRepositoryPort users
    ) {
        super(mapper, createNotification);
        this.audience = audience;
        this.users = users;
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
    protected List<Recipient> resolveRecipients(ExamAppealScheduledEvent event) {
        NotificationContent content = contentFor(event);
        return users.findAllById(audience.whoCanBook(event.appealId())).stream()
            .map(user -> Recipient.of(user, content))
            .toList();
    }

    static NotificationContent contentFor(ExamAppealScheduledEvent event) {
        String date = event.date().toString();
        return event.moduleName() == null
            ? NotificationContent.of("exam-appeal-scheduled", event.courseName(), date)
            : NotificationContent.of("exam-appeal-scheduled.module", event.courseName(), date, event.moduleName());
    }
}
