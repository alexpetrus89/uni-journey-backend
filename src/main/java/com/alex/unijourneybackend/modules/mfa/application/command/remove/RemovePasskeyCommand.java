package com.alex.unijourneybackend.modules.mfa.application.command.remove;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;

import jakarta.validation.constraints.NotBlank;

/** {@code DELETE /api/v1/me/second-factor/passkeys/{id}}; nothing happens if it is already gone. */
public record RemovePasskeyCommand(@NotBlank String username, @NotBlank String passkeyId, boolean proved) implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() { return AuditTarget.of("ACCOUNT", username); }
}
