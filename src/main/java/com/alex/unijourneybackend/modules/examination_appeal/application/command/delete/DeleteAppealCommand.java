package com.alex.unijourneybackend.modules.examination_appeal.application.command.delete;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;

public record DeleteAppealCommand(String username, Long appealId) implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("APPEAL", appealId);
    }
}
