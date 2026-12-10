package com.alex.unijourneybackend.modules.student.application.command.graduate;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.validation.constraints.NotNull;

/**
 * An administrator awards the degree of the student's current career, dated today
 * ({@code POST /api/v1/students/{id}/graduation}).
 *
 * @param finalGrade out of 110
 * @param honors     "110 e lode", only with 110
 */
public record GraduateStudentCommand(
    @NotNull
    UserId id,
    int finalGrade,
    boolean honors
) implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("STUDENT", id);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("finalGrade", String.valueOf(finalGrade), "honors", String.valueOf(honors));
    }
}
