package com.alex.unijourneybackend.infrastructure.system.application;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;

/** {@code POST /api/v1/system/restart}: stops this instance so that its supervisor starts it again. */
public record RestartApplicationCommand() implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("APPLICATION", null);
    }


}
