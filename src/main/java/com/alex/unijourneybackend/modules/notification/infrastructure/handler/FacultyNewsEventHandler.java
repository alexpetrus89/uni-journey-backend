package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.domain.event.FacultyNewsEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractMultiRecipientNotificationEventHandler;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import tools.jackson.databind.ObjectMapper;

@Component
public class FacultyNewsEventHandler
    extends AbstractMultiRecipientNotificationEventHandler<FacultyNewsEvent> {

    private static final Logger LOG = LoggerFactory.getLogger(FacultyNewsEventHandler.class);

    private final UserRepositoryPort userPort;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final StudentRepositoryPort students;

    public FacultyNewsEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort userPort,
        DegreeCourseRepositoryPort degreeCourses,
        StudentRepositoryPort students
    ) {
        super(mapper, createNotification);
        this.userPort = userPort;
        this.degreeCourses = degreeCourses;
        this.students = students;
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

    /**
     * Every account with one of the target roles (students when none is given). With a
     * {@code degreeCourseName} the students are only those whose current career is active in
     * that degree course (none if it does not exist); the other roles are not narrowed.
     */
    @Override
    protected List<Recipient> resolveRecipients(FacultyNewsEvent event) {
        List<RoleType> roles = event.targetRoles() == null || event.targetRoles().isEmpty()
            ? List.of(RoleType.STUDENT)
            : event.targetRoles();

        Predicate<User> inDegreeCourse = degreeCourseFilter(event.degreeCourseName());
        NotificationContent content = NotificationContent.of("faculty-news", event.title()).withDetails(event.message());

        return roles.stream()
            .map(role -> Objects.requireNonNull(role, "Role must not be null"))
            .distinct()
            .flatMap(role -> userPort
                .findAllByRole(role, PageQuery.unpaged())
                .content()
                .stream()
                .filter(role == RoleType.STUDENT ? inDegreeCourse : user -> true))
            .map(user -> Recipient.of(user, content))
            .toList();
    }

    private Predicate<User> degreeCourseFilter(String degreeCourseName) {
        if (degreeCourseName == null || degreeCourseName.isBlank())
            return user -> true;

        Set<UserId> enrolled = degreeCourses.findByName(degreeCourseName.strip())
            .map(degreeCourse -> Set.copyOf(students.findActiveAccountIdsByDegreeCourse(degreeCourse.getId())))
            .orElseGet(() -> {
                LOG.warn("Faculty news for unknown degree course '{}': no student will receive it.", degreeCourseName);
                return Set.of();
            });
        return user -> enrolled.contains(user.getId());
    }


}