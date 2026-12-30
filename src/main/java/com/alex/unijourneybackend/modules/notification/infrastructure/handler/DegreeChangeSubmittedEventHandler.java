package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import java.util.List;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeSubmittedEvent;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractMultiRecipientNotificationEventHandler;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import tools.jackson.databind.ObjectMapper;

/** Tells a new request to change degree course to the professors who evaluate it. */
@Component
public class DegreeChangeSubmittedEventHandler extends AbstractMultiRecipientNotificationEventHandler<DegreeChangeSubmittedEvent> {

    private final ProfessorDuties duties;
    private final UserRepositoryPort users;

    public DegreeChangeSubmittedEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        ProfessorDuties duties,
        UserRepositoryPort users
    ) {
        super(mapper, createNotification);
        this.duties = duties;
        this.users = users;
    }

    @Override
    public String consumerName() {
        return "notification.degree-change-submitted";
    }

    @Override
    public String eventType() {
        return DegreeChangeSubmittedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<DegreeChangeSubmittedEvent> eventClass() {
        return DegreeChangeSubmittedEvent.class;
    }

    @Override
    protected List<Recipient> resolveRecipients(DegreeChangeSubmittedEvent event) {
        UserId student = new UserId(event.accountId());
        List<UserId> professors = duties.professorsOf(Duty.DEGREE_CHANGES, new DegreeCourseId(event.destinationId())).stream()
            .filter(professor -> !professor.equals(student))
            .toList();
        return users.findAllById(professors).stream()
            .map(user -> Recipient.of(user, contentFor(event)))
            .toList();
    }

    static NotificationContent contentFor(DegreeChangeSubmittedEvent event) {
        return NotificationContent.of("degree-change-submitted", event.destination());
    }
}
