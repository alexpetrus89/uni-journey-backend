package com.alex.unijourneybackend.modules.degree_change.application.command.reject;

import java.util.UUID;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** The professor rejects a request, and says why. */
public record RejectDegreeChangeCommand(@NotBlank String professor, @NotNull UUID id, String reasons)
    implements Command<EvaluationSheet>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("DEGREE_CHANGE", id);
    }
}
