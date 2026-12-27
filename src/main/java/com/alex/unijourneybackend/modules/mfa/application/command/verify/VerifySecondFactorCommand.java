package com.alex.unijourneybackend.modules.mfa.application.command.verify;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactorMethod;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** {@code POST /api/v1/auth/second-factor}: proves the second factor; an error if the code is not accepted. */
public record VerifySecondFactorCommand(@NotBlank String username, @NotNull SecondFactorMethod method, @NotBlank String code)
    implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() { return AuditTarget.of("ACCOUNT", username); }

    @Override
    public Map<String, String> auditDetails() { return method == null ? Map.of() : Map.of("method", method.name()); }

    @Override
    public String toString() { return "VerifySecondFactorCommand[username=%s, method=%s, code=******]".formatted(username, method); }
}
