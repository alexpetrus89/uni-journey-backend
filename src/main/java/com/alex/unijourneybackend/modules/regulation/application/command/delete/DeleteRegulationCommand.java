package com.alex.unijourneybackend.modules.regulation.application.command.delete;

import java.util.List;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;

import jakarta.validation.constraints.NotNull;

/** Gives up a regulation still to begin. */
public record DeleteRegulationCommand(@NotNull AcademicYear firstYear) implements Command<List<RegulationView>>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("REGULATION", firstYear);
    }
}
