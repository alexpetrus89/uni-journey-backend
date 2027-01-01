package com.alex.unijourneybackend.modules.student.application.command.enroll;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;

import jakarta.validation.constraints.NotBlank;

/**
 * The logged-in student starts a new career, a master degree after the bachelor
 * ({@code POST /api/v1/student/careers}).
 */
public record EnrollInDegreeCourseCommand(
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
) implements Command<CareerView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", username);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("degreeCourse", degreeCourseName);
    }
}
