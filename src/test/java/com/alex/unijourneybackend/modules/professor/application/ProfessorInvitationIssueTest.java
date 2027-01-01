package com.alex.unijourneybackend.modules.professor.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.common.domain.exception.InvalidInvitationException;
import com.alex.unijourneybackend.modules.professor.application.RegisterInvitedProfessorHandlerTest.InMemoryInvitations;
import com.alex.unijourneybackend.modules.professor.application.command.invite.CreateProfessorInvitationCommand;
import com.alex.unijourneybackend.modules.professor.application.command.invite.CreateProfessorInvitationHandler;
import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorInvitationView;
import com.alex.unijourneybackend.modules.professor.application.service.ProfessorInvitationChecker;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

/** Issuing an invitation (stored as a hash, e-mailed with its link) and checking it without consuming it. */
@ExtendWith(OutputCaptureExtension.class)
class ProfessorInvitationIssueTest {

    private static final Instant NOW = Instant.parse("2026-12-28T14:05:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final InMemoryInvitations invitations = new InMemoryInvitations();
    private final AccountDirectory accounts = mock(AccountDirectory.class);
    private final EmailSenderPort email = mock(EmailSenderPort.class);
    private final CreateProfessorInvitationHandler handler = new CreateProfessorInvitationHandler(
        invitations, accounts, email, CLOCK, Duration.ofDays(7), "https://uni.example");

    @ParameterizedTest
    @CsvSource({ "false,/registration", "true,/account/professor-invitation" })
    void theProfessorIsEmailedTheCodeAndTheRightPage(boolean hasAccount, String page, CapturedOutput output) {
        when(accounts.findByUsername("prof@uni.it"))
            .thenReturn(hasAccount ? Optional.of(mock(AccountSummary.class)) : Optional.empty());

        ProfessorInvitationView view = handler.handle(new CreateProfessorInvitationCommand("Prof@uni.it", "admin@uni.it"));

        ArgumentCaptor<EmailMessage> sent = ArgumentCaptor.forClass(EmailMessage.class);
        verify(email).send(sent.capture());
        assertThat(sent.getValue().to()).isEqualTo("prof@uni.it");
        assertThat(sent.getValue().template()).isEqualTo("professor-invitation");
        assertThat(sent.getValue().model())
            .containsEntry("code", view.code())
            .containsEntry("link", "https://uni.example" + page + "#invitation=" + view.code())
            .containsEntry("hasAccount", hasAccount)
            .containsEntry("expiry", OffsetDateTime.parse("2027-01-04T14:05Z"));
        assertThat(invitations.byHash).hasSize(1).doesNotContainKey(view.code());
        assertThat(output.getAll()).contains("issued by").doesNotContain(view.code());
    }

    @Test
    void theCheckAcceptsAUsableCodeWithoutConsumingIt() {
        String code = issue();
        ProfessorInvitationChecker checker = new ProfessorInvitationChecker(invitations, CLOCK);

        assertThatCode(() -> checker.requireRedeemable(code.toLowerCase(), "prof@uni.it")).doesNotThrowAnyException();

        assertThat(invitations.byHash.values()).allSatisfy(invitation -> assertThat(invitation.usedAt()).isNull());
    }

    @Test
    void theCheckRefusesAnUnknownExpiredOrUsedCodeAndAnotherEmail() {
        String code = issue();
        ProfessorInvitationChecker now = new ProfessorInvitationChecker(invitations, CLOCK);
        ProfessorInvitationChecker later = new ProfessorInvitationChecker(invitations, Clock.offset(CLOCK, Duration.ofDays(7)));

        assertThatThrownBy(() -> now.requireRedeemable("ZZZZ-ZZZZ-ZZZZ", "prof@uni.it")).isInstanceOf(InvalidInvitationException.class);
        assertThatThrownBy(() -> now.requireRedeemable(code, "intruder@uni.it")).isInstanceOf(InvalidInvitationException.class);
        assertThatThrownBy(() -> later.requireRedeemable(code, "prof@uni.it")).isInstanceOf(InvalidInvitationException.class);

        invitations.byHash.values().forEach(invitation -> invitation.redeem("prof@uni.it", NOW));
        assertThatThrownBy(() -> now.requireRedeemable(code, "prof@uni.it")).isInstanceOf(InvalidInvitationException.class);
    }

    private String issue() {
        when(accounts.findByUsername("prof@uni.it")).thenReturn(Optional.empty());
        return handler.handle(new CreateProfessorInvitationCommand("prof@uni.it", "admin@uni.it")).code();
    }
}
