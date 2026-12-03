package com.alex.unijourneybackend.modules.professor.application.command.addprofile;

import java.time.Clock;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.InvalidInvitationException;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorInvitationRepositoryPort;
import com.alex.unijourneybackend.modules.professor.application.service.ProfessorProfileService;
import com.alex.unijourneybackend.modules.professor.domain.model.ProfessorInvitation;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorInvitationCodes;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.application.readmodel.AccountRolesView;
import com.alex.unijourneybackend.modules.user.domain.model.User;

/**
 * Consumes the invitation and adds the professor profile in the same transaction: if the profile
 * cannot be created the rollback makes the invitation valid again.
 */
@Service
public class AddMyProfessorProfileHandler implements CommandHandler<AddMyProfessorProfileCommand, AccountRolesView> {

    private static final Logger log = LoggerFactory.getLogger(AddMyProfessorProfileHandler.class);

    private final AccountDirectory accounts;
    private final ProfessorInvitationRepositoryPort invitations;
    private final ProfessorProfileService profiles;
    private final Clock clock;

    public AddMyProfessorProfileHandler(
        AccountDirectory accounts,
        ProfessorInvitationRepositoryPort invitations,
        ProfessorProfileService profiles,
        Clock clock
    ) {
        this.accounts = accounts;
        this.invitations = invitations;
        this.profiles = profiles;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AccountRolesView handle(AddMyProfessorProfileCommand command) {
        AccountSummary account = accounts.requireByUsername(command.username());
        profiles.requireNoProfile(account.id());   // 409 PROFILE_EXISTS before consuming the invitation

        String codeHash = ProfessorInvitationCodes.hash(command.invitationCode());
        Objects.requireNonNull(codeHash, "Invitation code hash cannot be null");
        ProfessorInvitation invitation = invitations
            .findByCodeHashForUpdate(codeHash)
            .orElseThrow(() -> {
                log.warn("Professor profile requested with unknown invitation code by {}", account.username());
                return new InvalidInvitationException();
            });

        invitation.redeem(account.username(), clock.instant());   // bound to the account e-mail
        invitations.save(invitation);

        User updated = profiles.addProfile(account.id());
        log.info("{} became a professor with invitation {} issued by {}", account.username(), invitation.id(), invitation.issuedBy());
        return AccountRolesView.of(updated);
    }
}
