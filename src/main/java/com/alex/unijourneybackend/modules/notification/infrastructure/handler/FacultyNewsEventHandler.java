package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.domain.event.FacultyNewsEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractMultiRecipientNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import tools.jackson.databind.ObjectMapper;

@Component
public class FacultyNewsEventHandler
    extends AbstractMultiRecipientNotificationEventHandler<FacultyNewsEvent> {

    private final UserRepositoryPort userPort;

    public FacultyNewsEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort userPort
    ) {
        super(mapper, createNotification);
        this.userPort = userPort;
    }

    @Override
    public String consumerName() {
        return "notification.faculty-news";
    }

    @Override
    public String eventType() {
        return FacultyNewsEvent.EVENT_TYPE;
    }

    @Override
    protected Class<FacultyNewsEvent> eventClass() {
        return FacultyNewsEvent.class;
    }

    @Override
    protected int expiresInDays() {
        return 14;
    }

    @Override
    protected List<Recipient> resolveRecipients(FacultyNewsEvent event) {
        List<RoleType> roles = event.targetRoles() == null || event.targetRoles().isEmpty()
            ? List.of(RoleType.STUDENT)
            : event.targetRoles();

        return roles.stream()
            .map(role -> Objects.requireNonNull(role, "Role must not be null"))
            .flatMap(role -> userPort
                .findAllByRole(role, PageQuery.unpaged())
                .content()
                .stream())
            // TODO: applicare il filtro degreeCourseName quando sarà disponibile
            // una query dedicata nel repository.
            .map(user -> Recipient.of(user, NotificationContent.of("faculty-news", event.title()).withDetails(event.message())))
            .toList();
    }


}