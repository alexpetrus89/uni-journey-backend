package com.alex.unijourneybackend.modules.student.application.command.addprofile;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.user.application.readmodel.AccountRolesView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;

import jakarta.validation.constraints.NotBlank;

/** The logged-in account becomes a student ({@code POST /api/v1/me/profiles/student}). */
public record AddMyStudentProfileCommand(
    @NotBlank
    String username,

    @NotBlank(message = "Degree course is required")
    String degreeCourseName,

    // null: the first curriculum of the degree course, if it has any
    String curriculum,

    @NotBlank(message = "ordering is required")
    String ordering,

    // the bachelor's degree of another university, for a master; null: none
    ExternalDegree externalDegree
) implements Command<AccountRolesView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", username);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("role", "STUDENT");
    }
}
