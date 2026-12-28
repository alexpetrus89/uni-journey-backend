package com.alex.unijourneybackend.modules.course.application.command.unassignprofessor;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentView;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;

import jakarta.validation.constraints.NotNull;

/**
 * Leaves the course, or one of its modules, without a professor.
 *
 * @param moduleId the module of an integrated course, null for the course itself
 */
public record UnassignProfessorCommand(@NotNull CourseId courseId, CourseModuleId moduleId)
    implements Command<CourseAssignmentView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("COURSE", courseId);
    }

    @Override
    public Map<String, String> auditDetails() {
        return moduleId == null
            ? Map.of()
            : Map.of("module", moduleId.toString());
    }
}
