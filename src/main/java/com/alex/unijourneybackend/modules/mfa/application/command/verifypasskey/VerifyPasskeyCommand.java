package com.alex.unijourneybackend.modules.mfa.application.command.verifypasskey;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyChallenge;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactorMethod;

import jakarta.validation.constraints.NotBlank;

/** {@code POST /api/v1/auth/second-factor/passkey}: an error if the signature is not accepted. */
public record VerifyPasskeyCommand(@NotBlank String username, PasskeyChallenge challenge, @NotBlank String answer)
    implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() { return AuditTarget.of("ACCOUNT", username); }

    @Override
    public Map<String, String> auditDetails() { return Map.of("method", SecondFactorMethod.PASSKEY.name()); }

    @Override
    public String toString() { return "VerifyPasskeyCommand[username=%s]".formatted(username); }
}
