package com.alex.unijourneybackend.modules.professor.application.command.invite;

import java.time.Clock;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorInvitationRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.ProfessorInvitation;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorInvitationCodes;
import com.alex.unijourneybackend.modules.professor.web.dto.response.ProfessorInvitationResponse;

/**
 * Emette un invito e restituisce il codice in chiaro: e' l'unica volta che esiste fuori dalla
 * memoria, perche' nel DB resta solo l'hash. Il codice non viene mai loggato.
 */
@Service
public class CreateProfessorInvitationHandler
    implements CommandHandler<CreateProfessorInvitationCommand, ProfessorInvitationResponse> {

    private static final Logger log = LoggerFactory.getLogger(CreateProfessorInvitationHandler.class);

    private final ProfessorInvitationRepositoryPort invitations;
    private final Clock clock;
    private final Duration validity;

    public CreateProfessorInvitationHandler(
        ProfessorInvitationRepositoryPort invitations,
        Clock clock,
        @Value("${unijourney.professor-invitation.validity:7d}") Duration validity
    ) {
        this.invitations = invitations;
        this.clock = clock;
        this.validity = validity;
    }

    @Override
    @Transactional
    public ProfessorInvitationResponse handle(CreateProfessorInvitationCommand command) {
        String code = ProfessorInvitationCodes.generate();
        ProfessorInvitation invitation = ProfessorInvitation.issue(
            ProfessorInvitationCodes.hash(code), command.email(), command.issuedBy(), clock.instant(), validity);

        invitations.save(invitation);
        log.info("Professor invitation {} issued by {} for {}, expires {}",
            invitation.id(), invitation.issuedBy(), invitation.email(), invitation.expiresAt());

        return new ProfessorInvitationResponse(code, invitation.email(), invitation.expiresAt());
    }
}
