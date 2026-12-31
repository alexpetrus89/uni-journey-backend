package com.alex.unijourneybackend.modules.institution.application.command.savenotice;

import java.util.List;
import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

import jakarta.validation.constraints.NotNull;

/** A new notice on the pages. */
public record AddNoticeCommand(@NotNull Notice notice) implements Command<List<Notice>>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("NOTICE", notice.id());
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("from", notice.startsOn().toString(), "to", notice.endsOn().toString());
    }
}
