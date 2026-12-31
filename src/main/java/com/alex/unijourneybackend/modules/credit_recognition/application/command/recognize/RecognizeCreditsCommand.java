package com.alex.unijourneybackend.modules.credit_recognition.application.command.recognize;

import java.util.List;
import java.util.UUID;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** The professor says which exams count: they enter the booklet. */
public record RecognizeCreditsCommand(@NotBlank String professor, @NotNull UUID id, String note, @NotEmpty List<Recognition> recognitions) implements Command<CreditSheet>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("CREDIT_RECOGNITION", id);
    }
}
