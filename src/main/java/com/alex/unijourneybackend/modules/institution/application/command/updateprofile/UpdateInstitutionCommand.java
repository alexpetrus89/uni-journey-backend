package com.alex.unijourneybackend.modules.institution.application.command.updateprofile;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.domain.model.Institution;

import jakarta.validation.constraints.NotNull;

/** Changes the profile, on top of the version read. */
public record UpdateInstitutionCommand(@NotNull Institution institution, long version) implements Command<InstitutionSettings>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("INSTITUTION", null);
    }
}
