package com.alex.unijourneybackend.modules.curriculum.application.command.createdraft;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;

import jakarta.validation.constraints.NotBlank;

/** Starts a new curriculum, empty or from a published one. */
public record CreateCurriculumDraftCommand(@NotBlank String username, @NotBlank String degreeCourse, @NotBlank String name, String description, CurriculumId copyOf) implements Command<CurriculumDraftView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("DEGREE_COURSE", degreeCourse);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("curriculum", name);
    }
}
