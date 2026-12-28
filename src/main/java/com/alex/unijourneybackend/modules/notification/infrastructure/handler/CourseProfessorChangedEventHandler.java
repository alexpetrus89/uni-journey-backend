package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.domain.event.CourseProfessorChangedEvent;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractMultiRecipientNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import tools.jackson.databind.ObjectMapper;

/** Tells the professor who takes a course (or a module, or its coordination) and the one who leaves it. */
@Component
public class CourseProfessorChangedEventHandler extends AbstractMultiRecipientNotificationEventHandler<CourseProfessorChangedEvent> {

    private final UserRepositoryPort users;

    public CourseProfessorChangedEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort users
    ) {
        super(mapper, createNotification);
        this.users = users;
    }

    @Override
    public String consumerName() {
        return "notification.course-professor-changed";
    }

    @Override
    public String eventType() {
        return CourseProfessorChangedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<CourseProfessorChangedEvent> eventClass() {
        return CourseProfessorChangedEvent.class;
    }

    @Override
    protected List<Recipient> resolveRecipients(CourseProfessorChangedEvent event) {
        List<UserId> ids = Stream.of(event.previousProfessorId(), event.newProfessorId())
            .filter(Objects::nonNull).map(UserId::new).toList();
        return users.findAllById(ids).stream()
            .map(user -> Recipient.of(user, contentFor(event, user.getId().id().equals(event.newProfessorId()))))
            .toList();
    }

    static NotificationContent contentFor(CourseProfessorChangedEvent event, boolean assigned) {
        String key = "course-professor-changed." + event.role().name().toLowerCase(Locale.ROOT) + (assigned ? "-assigned" : "-removed");
        return event.moduleName() == null
            ? NotificationContent.of(key, event.courseName())
            : NotificationContent.of(key, event.courseName(), event.moduleName());
    }
}
