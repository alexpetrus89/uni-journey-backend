package com.alex.unijourneybackend.modules.institution.application.command.changelogo;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;

import jakarta.validation.constraints.NotNull;

/** From now on this is the logo. */
public record ChangeInstitutionLogoCommand(@NotNull byte[] content) implements Command<InstitutionSettings>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("INSTITUTION", null);
    }
}
