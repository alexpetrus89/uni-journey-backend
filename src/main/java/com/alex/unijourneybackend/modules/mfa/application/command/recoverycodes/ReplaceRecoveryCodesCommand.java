package com.alex.unijourneybackend.modules.mfa.application.command.recoverycodes;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.mfa.application.api.RecoveryCodes;

import jakarta.validation.constraints.NotBlank;

/** {@code POST /api/v1/me/second-factor/recovery-codes}: ten new codes, the old ones stop working. */
public record ReplaceRecoveryCodesCommand(@NotBlank String username, boolean proved) implements Command<RecoveryCodes>, Audited {

    @Override
    public AuditTarget auditTarget() { return AuditTarget.of("ACCOUNT", username); }
}
