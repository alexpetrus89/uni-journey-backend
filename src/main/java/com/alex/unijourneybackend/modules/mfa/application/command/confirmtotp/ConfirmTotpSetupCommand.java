package com.alex.unijourneybackend.modules.mfa.application.command.confirmtotp;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.mfa.application.api.RecoveryCodes;

import jakarta.validation.constraints.NotBlank;

/** {@code POST /api/v1/me/second-factor/totp/confirmation}: the first code turns the new secret on. */
public record ConfirmTotpSetupCommand(@NotBlank String username, @NotBlank String code, boolean proved)
    implements Command<RecoveryCodes>, Audited {

    @Override
    public AuditTarget auditTarget() { return AuditTarget.of("ACCOUNT", username); }

    @Override
    public String toString() { return "ConfirmTotpSetupCommand[username=%s, code=******]".formatted(username); }
}
