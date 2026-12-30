package com.alex.unijourneybackend.modules.degree_change.application.command.edit;

import java.util.UUID;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** The student changes the draft of a request. */
public record EditDegreeChangeCommand(@NotBlank String username, @NotNull UUID id, @NotNull Form form)
    implements Command<DegreeChangeView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("DEGREE_CHANGE", id);
    }
}
