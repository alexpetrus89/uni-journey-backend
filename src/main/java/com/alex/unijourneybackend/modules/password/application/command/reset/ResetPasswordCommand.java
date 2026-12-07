package com.alex.unijourneybackend.modules.password.application.command.reset;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;

public record ResetPasswordCommand(String token, String newPassword) implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("PASSWORD_RESET", null);
    }
}
