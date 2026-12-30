package com.alex.unijourneybackend.modules.curriculum.application.command.withdraw;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Stops offering a curriculum; who is enrolled keeps the plan. */
public record WithdrawCurriculumCommand(@NotBlank String username, @NotNull CurriculumId id) implements Command<CurriculumDeskView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("CURRICULUM", id);
    }
}
