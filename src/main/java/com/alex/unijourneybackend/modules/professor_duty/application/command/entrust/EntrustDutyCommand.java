package com.alex.unijourneybackend.modules.professor_duty.application.command.entrust;

import java.util.List;
import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;

import jakarta.validation.constraints.NotNull;

/** The professor holds the duty for the degree course from now on. */
public record EntrustDutyCommand(@NotNull DegreeCourseId degreeCourseId, @NotNull Duty duty, @NotNull ProfessorCode professorCode)
    implements Command<List<DutyView>>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("DEGREE_COURSE", degreeCourseId);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("duty", duty.name(), "professor", professorCode.value());
    }
}
