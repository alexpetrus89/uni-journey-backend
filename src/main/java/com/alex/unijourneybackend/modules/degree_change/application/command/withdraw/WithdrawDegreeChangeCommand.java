package com.alex.unijourneybackend.modules.degree_change.application.command.withdraw;

import java.util.UUID;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** The student withdraws a request already submitted. */
public record WithdrawDegreeChangeCommand(@NotBlank String username, @NotNull UUID id)
    implements Command<DegreeChangeView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("DEGREE_CHANGE", id);
    }
}
