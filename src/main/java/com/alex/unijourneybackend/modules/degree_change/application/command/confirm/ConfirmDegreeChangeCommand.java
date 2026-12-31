package com.alex.unijourneybackend.modules.degree_change.application.command.confirm;

import java.util.UUID;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** The student moves to the new degree course: the career left is closed and another starts. */
public record ConfirmDegreeChangeCommand(@NotBlank String username, @NotNull UUID id)
    implements Command<DegreeChangeView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("DEGREE_CHANGE", id);
    }
}
