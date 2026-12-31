package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionOpenedEvent;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractMultiRecipientNotificationEventHandler;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import tools.jackson.databind.ObjectMapper;

/** Tells the student that a file on the credits already earned was opened, and the professors that it waits for them. */
@Component
public class CreditRecognitionOpenedEventHandler extends AbstractMultiRecipientNotificationEventHandler<CreditRecognitionOpenedEvent> {

    private final ProfessorDuties duties;
    private final UserRepositoryPort users;

    public CreditRecognitionOpenedEventHandler(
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
        return "notification.credit-recognition-opened";
    }

    @Override
    public String eventType() {
        return CreditRecognitionOpenedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<CreditRecognitionOpenedEvent> eventClass() {
        return CreditRecognitionOpenedEvent.class;
    }

    @Override
    protected List<Recipient> resolveRecipients(CreditRecognitionOpenedEvent event) {
        UserId student = new UserId(event.accountId());
        Set<UserId> people = new LinkedHashSet<>(duties.professorsOf(Duty.CREDIT_RECOGNITIONS, new DegreeCourseId(event.degreeCourseId())));
        people.add(student);
        return users.findAllById(List.copyOf(people)).stream()
            .map(user -> Recipient.of(user, contentFor(event, user.getId().equals(student))))
            .toList();
    }

    static NotificationContent contentFor(CreditRecognitionOpenedEvent event, boolean forStudent) {
        return NotificationContent.of("credit-recognition-opened." + (forStudent ? "student" : "professor"), event.degreeCourse());
    }
}
