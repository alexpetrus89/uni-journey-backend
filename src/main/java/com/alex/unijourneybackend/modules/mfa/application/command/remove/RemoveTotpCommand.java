package com.alex.unijourneybackend.modules.mfa.application.command.remove;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;

import jakarta.validation.constraints.NotBlank;

/** {@code DELETE /api/v1/me/second-factor/totp}: allowed only while a passkey is left. */
public record RemoveTotpCommand(@NotBlank String username, boolean proved) implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() { return AuditTarget.of("ACCOUNT", username); }
}
