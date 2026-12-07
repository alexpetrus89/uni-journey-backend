package com.alex.unijourneybackend.modules.professor.application.command.delete;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResult;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public record DeleteProfessorCommand(UserId id) implements Command<DeletionResult>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", id);
    }
}
