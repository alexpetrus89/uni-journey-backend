package com.alex.unijourneybackend.modules.mfa.application.command.registerpasskey;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyChallenge;
import com.alex.unijourneybackend.modules.mfa.application.api.RecoveryCodes;
import com.alex.unijourneybackend.modules.mfa.domain.model.Passkey;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * {@code POST /api/v1/me/second-factor/passkeys}: the recovery codes come only with the first factor.
 *
 * @param challenge what the session kept since the options; null if nothing
 * @param answer    the authenticator's answer, JSON
 */
public record RegisterPasskeyCommand(
    @NotBlank String username,
    @NotBlank @Size(max = Passkey.MAX_LABEL) String label,
    PasskeyChallenge challenge,
    @NotBlank String answer,
    boolean proved
) implements Command<RecoveryCodes>, Audited {

    @Override
    public AuditTarget auditTarget() { return AuditTarget.of("ACCOUNT", username); }

    @Override
    public Map<String, String> auditDetails() { return label == null ? Map.of() : Map.of("label", label); }

    @Override
    public String toString() { return "RegisterPasskeyCommand[username=%s, label=%s]".formatted(username, label); }
}
