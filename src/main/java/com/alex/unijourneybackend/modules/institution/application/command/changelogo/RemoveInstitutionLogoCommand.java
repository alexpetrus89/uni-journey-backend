package com.alex.unijourneybackend.modules.institution.application.command.changelogo;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;

/** Back to the drawing of the application. */
public record RemoveInstitutionLogoCommand() implements Command<InstitutionSettings>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("INSTITUTION", null);
    }
}
