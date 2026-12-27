package com.alex.unijourneybackend.modules.mfa.application.command.reset;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.validation.constraints.NotNull;

/** {@code DELETE /api/v1/admins/{id}/second-factor} (super admin): an admin who lost phone and codes enrolls again. */
public record ResetSecondFactorCommand(@NotNull UserId accountId) implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() { return AuditTarget.of("ACCOUNT", accountId); }
}
