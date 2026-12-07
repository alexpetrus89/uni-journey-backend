package com.alex.unijourneybackend.modules.examination_appeal.application.command.cancelbooking;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;

public record CancelAppealBookingCommand(String username, Long appealId) implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("APPEAL", appealId);
    }
}
