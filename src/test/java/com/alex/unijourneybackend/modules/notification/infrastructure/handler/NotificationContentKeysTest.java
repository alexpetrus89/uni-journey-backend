package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;

import com.alex.unijourneybackend.infrastructure.email.MailTestSupport;
import com.alex.unijourneybackend.infrastructure.notification.email.TemplateNotificationContentRenderer;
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
            text(new ExamAppealEventHandler(mapper, create, users)
                .content(ExamAppealScheduledEvent.create("s@example.com", "Fisica", LocalDateTime.of(2027, 1, 20, 9, 30)))),
            "A new exam session for \"Fisica\" is scheduled on 2027-01-20 09:30.",
            text(new ExamOutcomeResolvedEventHandler(mapper, create, users)
                .content(ExamOutcomeResolvedEvent.create("s@example.com", "id", "Fisica", null))),
            "Your result for \"Fisica\" has been closed.");
        texts.forEach((actual, expected) -> assertThat(actual).isEqualTo(expected));
    }

    @Test
    void keysOfTheOtherHandlersExist() {
        for (String key : List.of("password-changed", "password-reset", "study-plan-updated", "user-registered",
                "user-registered.by-administrator", "user-deleted", "account-locked.owner")) {
            assertThat(text(NotificationContent.of(key))).as(key).isNotBlank();
        }
        assertThat(text(NotificationContent.of("account-locked.admin", "x@example.com"))).isEqualTo("Account locked: x@example.com");
        assertThat(text(NotificationContent.of("faculty-news", "Title"))).isEqualTo("Title");
    }
}
