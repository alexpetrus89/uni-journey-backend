package com.alex.unijourneybackend.modules.degree_change.application.command.accept;

import java.util.List;
import java.util.UUID;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** The professor accepts a request, with the exams that are recognised. */
public record AcceptDegreeChangeCommand(@NotBlank String professor, @NotNull UUID id, int entryYear, String note, @NotNull List<Recognition> recognitions)
    implements Command<EvaluationSheet>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("DEGREE_CHANGE", id);
    }
}
