package com.alex.unijourneybackend.modules.password.application.command.reset;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;

/** Consumes a link sent by e-mail; returns the username of its account. */
public record ResetPasswordCommand(String token, String newPassword) implements Command<String>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("PASSWORD_RESET", null);
    }
}
