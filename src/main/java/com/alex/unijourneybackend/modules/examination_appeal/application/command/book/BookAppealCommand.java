package com.alex.unijourneybackend.modules.examination_appeal.application.command.book;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;

public record BookAppealCommand(String username, Long appealId) implements Command<AppealView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("APPEAL", appealId);
    }
}
