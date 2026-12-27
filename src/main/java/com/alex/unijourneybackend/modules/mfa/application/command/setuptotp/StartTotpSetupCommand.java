package com.alex.unijourneybackend.modules.mfa.application.command.setuptotp;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.mfa.application.api.TotpSetup;

import jakarta.validation.constraints.NotBlank;

/**
 * {@code POST /api/v1/me/second-factor/totp}: a new secret for the authenticator app, in use once
 * its first code is confirmed.
 *
 * @param proved whether the session has already proved the second factor
 */
public record StartTotpSetupCommand(@NotBlank String username, boolean proved) implements Command<TotpSetup>, Audited {

    @Override
    public AuditTarget auditTarget() { return AuditTarget.of("ACCOUNT", username); }
}
