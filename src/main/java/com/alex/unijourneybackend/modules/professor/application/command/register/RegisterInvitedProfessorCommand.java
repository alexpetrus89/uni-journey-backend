package com.alex.unijourneybackend.modules.professor.application.command.register;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Registrazione pubblica di un professore: i dati e la password scelta sono in {@link RegisterProfessorCommand},
 * il codice d'invito e' a parte: l'obbligo dell'invito e' nel tipo, non in un campo che il client potrebbe omettere.
 */
public record RegisterInvitedProfessorCommand(
    @NotNull @Valid
    RegisterProfessorCommand registration,

    @NotBlank(message = "Invitation code is required")
    String invitationCode
) implements Command<RegistrationResult>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", registration == null ? null : registration.username());
    }
}
