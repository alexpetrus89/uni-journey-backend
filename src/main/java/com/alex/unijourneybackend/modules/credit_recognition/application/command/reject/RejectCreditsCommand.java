package com.alex.unijourneybackend.modules.credit_recognition.application.command.reject;

import java.util.UUID;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** No exam counts, and why. */
public record RejectCreditsCommand(@NotBlank String professor, @NotNull UUID id, String reasons) implements Command<CreditSheet>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("CREDIT_RECOGNITION", id);
    }
}
