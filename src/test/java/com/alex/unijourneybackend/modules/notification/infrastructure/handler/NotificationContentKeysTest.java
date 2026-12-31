package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;

import com.alex.unijourneybackend.infrastructure.email.MailTestSupport;
import com.alex.unijourneybackend.infrastructure.notification.email.TemplateNotificationContentRenderer;
import com.alex.unijourneybackend.modules.course.domain.event.CourseProfessorChangedEvent;
import com.alex.unijourneybackend.modules.course.domain.event.CourseProfessorChangedEvent.Role;
import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionEvaluatedEvent;
import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionOpenedEvent;
import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeEvaluatedEvent;
import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeSubmittedEvent;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealBookedEvent;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealBookingCancelledEvent;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealScheduledEvent;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeAcceptedEvent;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeEvent;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeResolvedEvent;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;

import tools.jackson.databind.ObjectMapper;

/** The handlers pass data only; the texts come from mail/messages.properties. */
class NotificationContentKeysTest {

    private final MessageSource messages = MailTestSupport.messages();
    private final TemplateNotificationContentRenderer renderer =
        new TemplateNotificationContentRenderer(messages, MailTestSupport.composer(messages));
    private final ObjectMapper mapper = mock(ObjectMapper.class);
    private final CreateNotificationUseCase create = mock(CreateNotificationUseCase.class);
    private final UserRepositoryPort users = mock(UserRepositoryPort.class);

    private String text(NotificationContent content) {
        return renderer.render(content).text();
    }

    @Test
    void examResults() {
        Function<ExamOutcomeEvent, String> of = e -> text(ExamOutcomeEventHandler.contentFor(e));
        LocalDate day = LocalDate.of(2026, 12, 1);
        assertThat(of.apply(ExamOutcomeEvent.create("s@example.com", "Analisi I", day, true, 27, false)))
            .isEqualTo("Result for \"Analisi I\" (2026-12-01): 27/30.");
        assertThat(of.apply(ExamOutcomeEvent.create("s@example.com", "Analisi I", day, true, 30, true)))
            .isEqualTo("Result for \"Analisi I\" (2026-12-01): 30/30 cum laude.");
        assertThat(of.apply(ExamOutcomeEvent.create("s@example.com", "Analisi I", day, false, 0, false)))
            .isEqualTo("Result for \"Analisi I\" (2026-12-01): absent.");
    }

    @Test
    void everySingleRecipientHandlerHasItsText() {
        Map<String, String> texts = Map.of(
            text(new ExamAcceptedEventHandler(mapper, create, users)
                .content(ExamOutcomeAcceptedEvent.create("s@example.com", "id", "Fisica", 28))),
            "Grade 28 for \"Fisica\" registered in your booklet.",
            text(new ExamAppealBookedEventHandler(mapper, create, users)
                .content(ExamAppealBookedEvent.create("s@example.com", "id", "Fisica"))),
            "Appeal for \"Fisica\" booked successfully.",
            text(new ExamAppealBookingCancelledEventHandler(mapper, create, users)
                .content(ExamAppealBookingCancelledEvent.create("s@example.com", "id", "Fisica"))),
            "Booking for \"Fisica\" cancelled.",
            text(new ExamOutcomeResolvedEventHandler(mapper, create, users)
                .content(ExamOutcomeResolvedEvent.create("s@example.com", "id", "Fisica", null))),
            "Your result for \"Fisica\" has been closed.");
        texts.forEach((actual, expected) -> assertThat(actual).isEqualTo(expected));
    }

    @Test
    void newAppeals() {
        LocalDate day = LocalDate.of(2027, 1, 20);
        assertThat(text(ExamAppealEventHandler.contentFor(ExamAppealScheduledEvent.create(7L, "Fisica", null, day))))
            .isEqualTo("A new exam session for \"Fisica\" is scheduled on 2027-01-20.");
        assertThat(text(ExamAppealEventHandler.contentFor(ExamAppealScheduledEvent.create(7L, "Tecnologia", "Materiali", day))))
            .isEqualTo("A new exam session for the module \"Materiali\" of \"Tecnologia\" is scheduled on 2027-01-20.");
    }

    @Test
    void aChangeOfDegreeCourseSpeaksToTheProfessorAndToTheStudent() {
        assertThat(text(DegreeChangeSubmittedEventHandler.contentFor(
            DegreeChangeSubmittedEvent.create(UUID.randomUUID(), UUID.randomUUID(), "Gestionale", Instant.EPOCH))))
            .isEqualTo("A student asks to move to Gestionale: the request waits for your evaluation.");
        assertThat(text(DegreeChangeEvaluatedEventHandler.contentFor(
            DegreeChangeEvaluatedEvent.create("s@example.com", "Gestionale", true, null, Instant.EPOCH))))
            .isEqualTo("Your request to move to Gestionale has been accepted. The recognised exams are in \"My requests\".");
        NotificationContent rejected = DegreeChangeEvaluatedEventHandler.contentFor(
            DegreeChangeEvaluatedEvent.create("s@example.com", "Gestionale", false, "Too few CFU", Instant.EPOCH));
        assertThat(text(rejected)).startsWith("Your request to move to Gestionale has been rejected.");
        assertThat(rejected.details()).isEqualTo("Too few CFU");
    }

    @Test
    void theCreditsAlreadyEarnedSpeakToTheProfessorAndToTheStudent() {
        CreditRecognitionOpenedEvent opened = CreditRecognitionOpenedEvent.create(UUID.randomUUID(), UUID.randomUUID(), "Gestionale", Instant.EPOCH);
        assertThat(text(CreditRecognitionOpenedEventHandler.contentFor(opened, true))).startsWith("You have already passed exams that are in Gestionale");
        assertThat(text(CreditRecognitionOpenedEventHandler.contentFor(opened, false))).startsWith("A student enrolled in Gestionale has already passed");
        assertThat(text(CreditRecognitionEvaluatedEventHandler.contentFor(
            CreditRecognitionEvaluatedEvent.create("s@example.com", "Gestionale", true, null, Instant.EPOCH))))
            .isEqualTo("Exams you had already passed now count in Gestionale: you find them in your booklet.");
        NotificationContent rejected = CreditRecognitionEvaluatedEventHandler.contentFor(
            CreditRecognitionEvaluatedEvent.create("s@example.com", "Gestionale", false, "Another programme", Instant.EPOCH));
        assertThat(text(rejected)).startsWith("None of the exams you had already passed counts in Gestionale.");
        assertThat(rejected.details()).isEqualTo("Another programme");
    }

    @Test
    void everyChangeOfProfessorHasItsTextForWhoArrivesAndWhoLeaves() {
        for (Role role : Role.values()) {
            CourseProfessorChangedEvent event = CourseProfessorChangedEvent.create(
                "Tecnologia", role == Role.MODULE ? "Materiali" : null, role, UUID.randomUUID(), UUID.randomUUID());
            for (boolean assigned : new boolean[] {true, false})
                assertThat(text(CourseProfessorChangedEventHandler.contentFor(event, assigned))).as("%s %s", role, assigned)
                    .contains("\"Tecnologia\"").doesNotContain("{", "null")
                    .matches(t -> role != Role.MODULE || t.contains("\"Materiali\""));
        }
    }

    /** communication.notifications.message holds 255 characters: a longer text never reaches anybody. */
    @Test
    void theFixedTextsFitTheColumn() throws Exception {
        Properties all = new Properties();
        try (Reader in = new InputStreamReader(getClass().getResourceAsStream("/mail/messages.properties"), StandardCharsets.UTF_8)) {
            all.load(in);
        }
        assertThat(all.stringPropertyNames())
            .filteredOn(key -> key.startsWith("notification.") && key.endsWith(".text"))
            .isNotEmpty()
            .allSatisfy(key -> assertThat(all.getProperty(key).replace("''", "'")).as(key).hasSizeLessThanOrEqualTo(255));
    }

    @Test
    void keysOfTheOtherHandlersExist() {
        for (String key : List.of("password-changed", "password-reset", "study-plan-updated", "user-registered",
                "user-registered.by-administrator", "user-deleted", "account-locked.owner")) {
            assertThat(text(NotificationContent.of(key))).as(key).isNotBlank();
        }
        assertThat(text(NotificationContent.of("account-locked.admin", "x@example.com"))).isEqualTo("Repeated failed sign-ins, now paused: x@example.com");
        assertThat(text(NotificationContent.of("faculty-news", "Title"))).isEqualTo("Title");
    }
}
