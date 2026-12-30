package com.alex.unijourneybackend.modules.degree_change.application.command.attach;

import java.util.UUID;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** The student adds a file to a draft. */
public record AttachDegreeChangeFileCommand(@NotBlank String username, @NotNull UUID id, String fileName, @NotNull byte[] content)
    implements Command<DegreeChangeView>, Audited { // NOSONAR java:S6218 never compared

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("DEGREE_CHANGE", id);
    }
}
