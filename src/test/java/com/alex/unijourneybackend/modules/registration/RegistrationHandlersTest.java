package com.alex.unijourneybackend.modules.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.InvalidInvitationException;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorInvitations;
import com.alex.unijourneybackend.modules.registration.application.InvalidActivationLinkException;
import com.alex.unijourneybackend.modules.registration.application.command.activate.ActivateRegistrationCommand;
import com.alex.unijourneybackend.modules.registration.application.command.activate.ActivateRegistrationHandler;
import com.alex.unijourneybackend.modules.registration.application.command.request.RequestRegistrationCommand;
import com.alex.unijourneybackend.modules.registration.application.command.request.RequestRegistrationHandler;
import com.alex.unijourneybackend.modules.registration.application.port.out.PendingRegistrationRepositoryPort;
import com.alex.unijourneybackend.modules.registration.domain.model.PendingRegistration;
import com.alex.unijourneybackend.modules.registration.domain.model.RegistrationData;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfiles;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@ExtendWith(OutputCaptureExtension.class)
class RegistrationHandlersTest {

    private static final Instant NOW = Instant.parse("2026-12-09T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String BASE_URL = "https://uni.example";

    private final PendingRegistrationRepositoryPort port = mock(PendingRegistrationRepositoryPort.class);
    private final AccountDirectory accounts = mock(AccountDirectory.class);
    private final ProfessorInvitations invitations = mock(ProfessorInvitations.class);
    private final StudentProfiles students = mock(StudentProfiles.class);
    private final EmailSenderPort email = mock(EmailSenderPort.class);
    private final RequestRegistrationHandler request = new RequestRegistrationHandler(port, accounts, invitations, students, email, CLOCK, BASE_URL, "/activate-account");

    private static final RegistrationData DATA = new RegistrationData("mario.rossi@example.com", "Mario", "Rossi",
        LocalDate.of(1980, 5, 15), "RSSMRA80E15H501Z", "Via Roma 1", "Milano", "IT", "20121", "+39021234567",
        RoleType.STUDENT, "INGEGNERIA INFORMATICA", "Automazione", "ORD270", null, null);

    @Test
    void aNewPersonGetsTheActivationLinkAndOnlyTheTokenHashIsStored(CapturedOutput output) {
        when(accounts.findByUsername(anyString())).thenReturn(Optional.empty());
        when(accounts.findByTaxCode(anyString())).thenReturn(Optional.empty());

        request.handle(new RequestRegistrationCommand(DATA));

        ArgumentCaptor<PendingRegistration> saved = ArgumentCaptor.forClass(PendingRegistration.class);
        verify(port).save(saved.capture());
        ArgumentCaptor<EmailMessage> sent = ArgumentCaptor.forClass(EmailMessage.class);
        verify(email).send(sent.capture());
        assertThat(sent.getValue().to()).isEqualTo("mario.rossi@example.com");
        assertThat(sent.getValue().template()).isEqualTo("registration-activation");
        assertThat(sent.getValue().model()).containsEntry("firstName", "Mario").containsEntry("hours", 24L);
        String link = (String) sent.getValue().model().get("link");
        assertThat(link).startsWith(BASE_URL + "/activate-account#token=");
        String token = link.substring(link.indexOf("token=") + "token=".length());
        assertThat(saved.getValue().tokenHash()).isEqualTo(OneTimeTokens.hash(token)).isNotEqualTo(token);
        assertThat(output.getAll()).contains("waiting for confirmation").doesNotContain(token);
        assertThat(saved.getValue().expiresAt()).isEqualTo(NOW.plus(PendingRegistration.VALIDITY));
    }

    @Test
    void anExistingEmailIsToldToSignInAndNothingIsStored() {
        when(accounts.findByUsername("mario.rossi@example.com")).thenReturn(Optional.of(summary("mario.rossi@example.com")));

        request.handle(new RequestRegistrationCommand(DATA));

        ArgumentCaptor<EmailMessage> sent = ArgumentCaptor.forClass(EmailMessage.class);
        verify(email).send(sent.capture());
        assertThat(sent.getValue().to()).isEqualTo("mario.rossi@example.com");
        assertThat(sent.getValue().template()).isEqualTo("registration-already-registered");
        verify(port, never()).save(any());
    }

    @Test
    void aTaxCodeOfAnotherAccountWarnsItsHolderNotTheEnteredAddress() {
        when(accounts.findByUsername(anyString())).thenReturn(Optional.empty());
        when(accounts.findByTaxCode("RSSMRA80E15H501Z")).thenReturn(Optional.of(summary("real.mario@example.com")));

        request.handle(new RequestRegistrationCommand(DATA));

        ArgumentCaptor<EmailMessage> sent = ArgumentCaptor.forClass(EmailMessage.class);
        verify(email).send(sent.capture());   // exactly one e-mail, to the holder
        assertThat(sent.getValue().to()).isEqualTo("real.mario@example.com");
        assertThat(sent.getValue().template()).isEqualTo("registration-tax-code-in-use");
        verify(port, never()).save(any());
    }

    /** What could only fail when the link is opened is refused when it is asked for. */
    @Test
    void anImpossibleRequestIsRefusedBeforeLookingAtTheAccounts() {
        RegistrationData postcode = new RegistrationData(DATA.username(), "Mario", "Rossi", DATA.dob(), DATA.taxCode(), "Via Roma 1", "Milano", "IT",
            "SW1A 1AA", DATA.phone(), RoleType.STUDENT, DATA.degreeCourse(), null, "ORD270", null, null);
        assertThatThrownBy(() -> request.handle(new RequestRegistrationCommand(postcode))).isInstanceOf(DomainValidationException.class);

        doThrow(new DomainValidationException("declare it")).when(students).requireEntry(DATA.degreeCourse(), null);
        assertThatThrownBy(() -> request.handle(new RequestRegistrationCommand(DATA))).isInstanceOf(DomainValidationException.class);

        verifyNoInteractions(accounts, email, port);
    }

    @Test
    void aWrongInvitationCodeIsRefusedBeforeLookingAtTheAccounts() {
        doThrow(new InvalidInvitationException()).when(invitations).requireRedeemable("ABCD-EFGH-JKMN", "mario.rossi@example.com");
        RequestRegistrationCommand command = new RequestRegistrationCommand(professor());

        assertThatThrownBy(() -> request.handle(command)).isInstanceOf(InvalidInvitationException.class);

        verifyNoInteractions(accounts, email, port);
    }

    @Test
    void anInvitedProfessorGetsTheActivationLinkAndAStudentNeedsNoInvitation() {
        when(accounts.findByUsername(anyString())).thenReturn(Optional.empty());
        when(accounts.findByTaxCode(anyString())).thenReturn(Optional.empty());

        request.handle(new RequestRegistrationCommand(DATA));
        verifyNoInteractions(invitations);
        request.handle(new RequestRegistrationCommand(professor()));

        verify(invitations).requireRedeemable("ABCD-EFGH-JKMN", "mario.rossi@example.com");
        verify(port, times(2)).save(any());
    }

    @Test
    void aValidLinkCreatesTheAccountAndForgetsTheRequest() {
        CommandBus bus = mock(CommandBus.class);
        Command<RegistrationResult> registration = new Command<>() {};
        when(bus.dispatch(registration)).thenReturn(new RegistrationResult("id", "mario.rossi@example.com", "STUDENT", "ok", "100001"));
        when(port.findByTokenHashForUpdate(OneTimeTokens.hash("tok"))).thenReturn(Optional.of(pending(NOW.plusSeconds(60))));

        RegistrationResult result = activate(bus).handle(new ActivateRegistrationCommand("tok", registration));

        assertThat(result.referenceCode()).isEqualTo("100001");
        verify(port).deleteByUsername("mario.rossi@example.com");
    }

    @Test
    void anExpiredOrUnknownLinkIsRefusedWithoutCreatingAnything() {
        CommandBus bus = mock(CommandBus.class);
        when(port.findByTokenHashForUpdate(OneTimeTokens.hash("old"))).thenReturn(Optional.of(pending(NOW)));

        ActivateRegistrationHandler handler = activate(bus);
        ActivateRegistrationCommand expired = new ActivateRegistrationCommand("old", new Command<>() {});
        ActivateRegistrationCommand unknown = new ActivateRegistrationCommand("unknown", new Command<>() {});

        assertThatThrownBy(() -> handler.handle(expired))
            .isInstanceOf(InvalidActivationLinkException.class);
        assertThatThrownBy(() -> handler.handle(unknown))
            .isInstanceOf(InvalidActivationLinkException.class);
        verify(bus, never()).dispatch(any());
        verify(port, never()).deleteByUsername(anyString());
    }

    @SuppressWarnings("unchecked")
    private ActivateRegistrationHandler activate(CommandBus bus) {
        ObjectProvider<CommandBus> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(bus);
        return new ActivateRegistrationHandler(port, provider, CLOCK);
    }

    private static RegistrationData professor() {
        return new RegistrationData(DATA.username(), DATA.firstName(), DATA.lastName(), DATA.dob(), DATA.taxCode(), DATA.street(),
            DATA.city(), DATA.country(), DATA.zip(), DATA.phone(), RoleType.PROFESSOR, null, null, null, "ABCD-EFGH-JKMN", null);
    }

    private static PendingRegistration pending(Instant expiresAt) {
        return new PendingRegistration(1L, "hash", DATA, NOW.minusSeconds(3600), expiresAt);
    }

    private static AccountSummary summary(String username) {
        return new AccountSummary(UserId.newId(), username, "Mario", "Rossi", LocalDate.of(1980, 5, 15), 46,
            "RSSMRA80E15H501Z", "+39021234567", "Via Roma 1", "Milano", "IT", "20121", Set.of(RoleType.STUDENT));
    }
}
