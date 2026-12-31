package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.course.domain.event.CourseProfessorChangedEvent;
import com.alex.unijourneybackend.modules.course.domain.event.CourseProfessorChangedEvent.Role;
import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionOpenedEvent;
import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeSubmittedEvent;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.AppealAudience;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealScheduledEvent;
import com.alex.unijourneybackend.modules.notification.application.command.CreateNotificationCommand;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import tools.jackson.databind.ObjectMapper;

/** From the event as it travels on Kafka (JSON) to one notification for each recipient. */
class MultiRecipientHandlersTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final List<CreateNotificationCommand> created = new ArrayList<>();

    private final UserId anna = UserId.newId();
    private final UserId bruno = UserId.newId();

    @BeforeEach
    void setUp() {
        Map<UserId, User> all = Map.of(anna, user(anna, "anna@example.com"), bruno, user(bruno, "bruno@example.com"));
        when(users.findAllById(anyCollection())).thenAnswer(inv ->
            inv.<Collection<UserId>>getArgument(0).stream().map(all::get).toList());
    }

    @Test
    void aNewAppealReachesEveryStudentWhoCanBookIt() {
        AppealAudience audience = mock(AppealAudience.class);
        when(audience.whoCanBook(42L)).thenReturn(List.of(anna, bruno));

        new ExamAppealEventHandler(mapper, this::create, audience, users)
            .handle(envelope(ExamAppealScheduledEvent.create(42L, "Fisica", null, LocalDate.of(2027, 1, 20))));

        assertThat(created).extracting(c -> c.recipient().username()).containsExactly("anna@example.com", "bruno@example.com");
        assertThat(created).allSatisfy(c -> {
            assertThat(c.type()).isEqualTo("EXAM_APPEAL_SCHEDULED");
            assertThat(c.channels()).containsExactlyInAnyOrder(NotificationChannel.EMAIL, NotificationChannel.WEB_SOCKET);
        });
    }

    @Test
    void aChangeOfProfessorTellsEachTheirOwnSide() {
        handler().handle(envelope(CourseProfessorChangedEvent.create("Tecnologia", "Materiali", Role.MODULE, anna.id(), bruno.id())));

        assertThat(created).extracting(c -> c.recipient().username(), c -> c.content().key()).containsExactly(
            tuple("anna@example.com", "course-professor-changed.module-removed"),
            tuple("bruno@example.com", "course-professor-changed.module-assigned"));
    }

    @Test
    void aCourseLeftWithoutProfessorTellsOnlyWhoLeaves() {
        handler().handle(envelope(CourseProfessorChangedEvent.create("Fisica", null, Role.TEACHER, anna.id(), null)));

        assertThat(created).extracting(c -> c.recipient().username(), c -> c.content().key())
            .containsExactly(tuple("anna@example.com", "course-professor-changed.teacher-removed"));
    }

    @Test
    void aRequestToChangeDegreeCourseReachesWhoEvaluatesItButNotWhoWroteIt() {
        DegreeCourseId destination = DegreeCourseId.newId();
        ProfessorDuties duties = mock(ProfessorDuties.class);
        when(duties.professorsOf(Duty.DEGREE_CHANGES, destination)).thenReturn(List.of(anna, bruno));

        new DegreeChangeSubmittedEventHandler(mapper, this::create, duties, users)
            .handle(envelope(DegreeChangeSubmittedEvent.create(anna.id(), destination.id(), "Gestionale", Instant.EPOCH)));

        assertThat(created).extracting(c -> c.recipient().username()).containsExactly("bruno@example.com");
    }

    @Test
    void theCreditsAlreadyEarnedAreToldToTheStudentAndToWhoEvaluates() {
        DegreeCourseId degreeCourse = new DegreeCourseId(UUID.randomUUID());
        ProfessorDuties duties = mock(ProfessorDuties.class);
        // Anna is the student, even if she holds the duty
        when(duties.professorsOf(Duty.CREDIT_RECOGNITIONS, degreeCourse)).thenReturn(List.of(anna, bruno));

        new CreditRecognitionOpenedEventHandler(mapper, this::create, duties, users)
            .handle(envelope(CreditRecognitionOpenedEvent.create(anna.id(), degreeCourse.id(), "Gestionale", Instant.EPOCH)));

        assertThat(created).extracting(c -> c.recipient().username()).containsExactlyInAnyOrder("anna@example.com", "bruno@example.com");
    }

    private CourseProfessorChangedEventHandler handler() {
        return new CourseProfessorChangedEventHandler(mapper, this::create, users);
    }

    private boolean create(CreateNotificationCommand command) {
        return created.add(command);
    }

    private DomainEventEnvelope envelope(DomainEvent event) {
        UUID id = event.eventId();
        return new DomainEventEnvelope(event.eventType(), id, mapper.writeValueAsString(event));
    }

    private static User user(UserId id, String username) {
        User user = mock(User.class);
        when(user.getId()).thenReturn(id);
        when(user.getUsername()).thenReturn(username);
        return user;
    }
}
