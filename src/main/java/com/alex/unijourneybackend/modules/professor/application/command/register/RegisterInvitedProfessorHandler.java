package com.alex.unijourneybackend.modules.professor.application.command.register;

import java.time.Clock;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.common.domain.exception.InvalidInvitationException;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorInvitationRepositoryPort;
import com.alex.unijourneybackend.modules.professor.application.service.ProfessorRegister;
import com.alex.unijourneybackend.modules.professor.domain.model.ProfessorInvitation;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorInvitationCodes;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;

/**
 * Consuma l'invito e crea il professore nella stessa transazione: se la creazione fallisce
 * (es. username gia' preso) il rollback rende di nuovo valido l'invito.
 */
@Service
public class RegisterInvitedProfessorHandler implements CommandHandler<RegisterInvitedProfessorCommand, RegistrationResponse> {

    private static final Logger log = LoggerFactory.getLogger(RegisterInvitedProfessorHandler.class);

    private final ProfessorInvitationRepositoryPort invitations;
    private final ProfessorRegister register;
    private final Clock clock;

    public RegisterInvitedProfessorHandler(ProfessorInvitationRepositoryPort invitations, ProfessorRegister register, Clock clock) {
        this.invitations = invitations;
        this.register = register;
        this.clock = clock;
    }

    @Override
    @Transactional(rollbackFor = DataAccessServiceException.class)
    @Retryable(
        retryFor = DataAccessServiceException.class,
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000)
    )
    public RegistrationResponse handle(RegisterInvitedProfessorCommand command) {
        String username = command.registration().username();
        String codeHash = ProfessorInvitationCodes.hash(command.invitationCode());
        Objects.requireNonNull(codeHash, "Invitation code hash cannot be null");

        ProfessorInvitation invitation = invitations
            .findByCodeHashForUpdate(codeHash)
            .orElseThrow(() -> {
                log.warn("Professor registration with unknown invitation code for {}", username);
                return new InvalidInvitationException();
            });

        invitation.redeem(username, clock.instant());
        invitations.save(invitation);

        RegistrationResponse response = register.register(command.registration());
        log.info("Professor {} registered with invitation {} issued by {}", username, invitation.id(), invitation.issuedBy());
        return response;
    }


}
