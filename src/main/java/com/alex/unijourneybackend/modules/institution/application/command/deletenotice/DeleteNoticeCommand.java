package com.alex.unijourneybackend.modules.institution.application.command.deletenotice;

import java.util.List;
import java.util.UUID;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

import jakarta.validation.constraints.NotNull;

/** Takes a notice away, over or not. */
public record DeleteNoticeCommand(@NotNull UUID id) implements Command<List<Notice>>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("NOTICE", id);
    }
}
