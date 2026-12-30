package com.alex.unijourneybackend.modules.curriculum.application.command.discarddraft;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Throws a draft away. */
public record DiscardCurriculumDraftCommand(@NotBlank String username, @NotNull CurriculumId id) implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("CURRICULUM", id);
    }
}
