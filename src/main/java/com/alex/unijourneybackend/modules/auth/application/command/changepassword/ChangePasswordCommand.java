package com.alex.unijourneybackend.modules.auth.application.command.changepassword;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.password_policy.application.validation.ValidPassword;

import jakarta.validation.constraints.NotBlank;

/** {@code PUT /api/v1/me/password}: the signed-in holder replaces the password they know. */
public record ChangePasswordCommand(
    @NotBlank String username,
    @NotBlank String currentPassword,
    @ValidPassword String newPassword
) implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", username);
    }

    /** Never the passwords, wherever a command ends up in a log. */
    @Override
    public String toString() {
        return "ChangePasswordCommand[username=" + username + "]";
    }
}
