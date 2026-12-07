package com.alex.unijourneybackend.modules.professor.application.command.invite;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorInvitationView;
import com.alex.unijourneybackend.modules.user.domain.model.User;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code email}: indirizzo del professore invitato, sara' il suo username. {@code issuedBy}: admin che emette l'invito. */
public record CreateProfessorInvitationCommand(
    @NotBlank(message = "Email is required")
    @Email
    @Size(max = User.USERNAME_MAX_LENGTH)
    String email,

    @NotBlank
    String issuedBy
) implements Command<ProfessorInvitationView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("INVITATION", email);
    }
}
