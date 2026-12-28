package com.alex.unijourneybackend.modules.professor.application.service;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.InvalidInvitationException;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorInvitations;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorInvitationRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorInvitationCodes;

@Service
public class ProfessorInvitationChecker implements ProfessorInvitations {

    private final ProfessorInvitationRepositoryPort invitations;
    private final Clock clock;

    public ProfessorInvitationChecker(ProfessorInvitationRepositoryPort invitations, Clock clock) {
        this.invitations = invitations;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public void requireRedeemable(String code, String email) {
        invitations.findByCodeHash(ProfessorInvitationCodes.hash(code))
            .filter(invitation -> invitation.isRedeemableBy(email, clock.instant()))
            .orElseThrow(InvalidInvitationException::new);
    }
}
