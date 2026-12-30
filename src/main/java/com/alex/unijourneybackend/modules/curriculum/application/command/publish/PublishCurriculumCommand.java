package com.alex.unijourneybackend.modules.curriculum.application.command.publish;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Offers what the draft says to who enrolls from now on. */
public record PublishCurriculumCommand(@NotBlank String username, @NotNull CurriculumId id, long version) implements Command<CurriculumDeskView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("CURRICULUM", id);
    }
}
