package com.alex.unijourneybackend.modules.regulation.application.command.save;

import java.util.List;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

import jakarta.validation.constraints.NotNull;

/** Changes a regulation still to begin, on top of the version read. */
public record ChangeRegulationCommand(@NotNull Regulation regulation, long version) implements Command<List<RegulationView>>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("REGULATION", regulation.firstYear());
    }
}
