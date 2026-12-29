package com.alex.unijourneybackend.modules.professor.application.command.invite;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorInvitationRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.ProfessorInvitation;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorInvitationCodes;
import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorInvitationView;

/**
 * Issues an invitation and e-mails it to the professor, with a link that fills the code in: to the
 * registration form, or to the account page when the address already has an account. The plain code
 * exists only in that e-mail and in the answer to the admin (who can pass it on if the e-mail gets
 * lost): the database keeps its hash and it is never logged. Hence a direct e-mail, not the outbox.
 */
@Service
public class CreateProfessorInvitationHandler
    implements CommandHandler<CreateProfessorInvitationCommand, ProfessorInvitationView> {

    /** E-mail template (templates/mail/{html,text}/professor-invitation); wording in mail/messages.properties. */
    static final String TEMPLATE = "professor-invitation";
    /** Frontend pages that read the code from {@code #invitation=}: the browser never sends a fragment to a server. */
    static final String REGISTRATION_URL = "/registration#invitation=";
    static final String ADD_PROFILE_URL = "/account/professor-invitation#invitation=";

    private static final DateTimeFormatter EXPIRY =
        DateTimeFormatter.ofPattern("d MMMM uuuu, HH:mm 'UTC'", Locale.ENGLISH).withZone(ZoneOffset.UTC);

    private static final Logger log = LoggerFactory.getLogger(CreateProfessorInvitationHandler.class);

    private final ProfessorInvitationRepositoryPort invitations;
    private final AccountDirectory accounts;
    private final EmailSenderPort emailSender;
    private final Clock clock;
    private final Duration validity;
    private final String frontendBaseUrl;

    public CreateProfessorInvitationHandler(
        ProfessorInvitationRepositoryPort invitations,
        AccountDirectory accounts,
        EmailSenderPort emailSender,
        Clock clock,
        @Value("${unijourney.professor-invitation.validity:7d}") Duration validity,
        @Value("${app.frontend.base-url}") String frontendBaseUrl
    ) {
        this.invitations = invitations;
        this.accounts = accounts;
        this.emailSender = emailSender;
        this.clock = clock;
        this.validity = validity;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    @Override
    @Transactional
    public ProfessorInvitationView handle(CreateProfessorInvitationCommand command) {
        String code = ProfessorInvitationCodes.generate();
        ProfessorInvitation invitation = ProfessorInvitation.issue(
            ProfessorInvitationCodes.hash(code), command.email(), command.issuedBy(), clock.instant(), validity);

        invitations.save(invitation);
        boolean hasAccount = accounts.findByUsername(invitation.email()).isPresent();
        emailSender.send(EmailMessage.of(invitation.email(), TEMPLATE, Map.of(
            "code", code,
            "link", frontendBaseUrl + (hasAccount ? ADD_PROFILE_URL : REGISTRATION_URL) + code,
            "hasAccount", hasAccount,
            "expiry", EXPIRY.format(invitation.expiresAt()))));
        log.info("Professor invitation {} issued by {} for {}, expires {}",
            invitation.id(), invitation.issuedBy(), invitation.email(), invitation.expiresAt());

        return new ProfessorInvitationView(code, invitation.email(), invitation.expiresAt());
    }
}
