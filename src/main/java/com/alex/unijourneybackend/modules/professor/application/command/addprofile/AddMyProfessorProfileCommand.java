package com.alex.unijourneybackend.modules.professor.application.command.addprofile;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.user.application.readmodel.AccountRolesView;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The logged-in account becomes a professor with an invitation ({@code POST /api/v1/me/profiles/professor}):
 * same rules as the public registration (code bound to the account e-mail, single use).
 */
public record AddMyProfessorProfileCommand(
    @NotBlank
    String username,

    @NotBlank(message = "Invitation code is required")
    @Size(max = 32, message = "Invitation code is too long")
    String invitationCode
) implements Command<AccountRolesView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", username);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("role", "PROFESSOR");
    }
}
