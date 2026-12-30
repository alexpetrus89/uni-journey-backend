package com.alex.unijourneybackend.modules.curriculum.application.command.revise;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Opens the draft that changes a published curriculum. */
public record ReviseCurriculumCommand(@NotBlank String username, @NotNull CurriculumId id) implements Command<CurriculumDraftView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("CURRICULUM", id);
    }
}
