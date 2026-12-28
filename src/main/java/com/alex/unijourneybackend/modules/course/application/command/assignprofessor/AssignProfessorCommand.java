package com.alex.unijourneybackend.modules.course.application.command.assignprofessor;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentView;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

import jakarta.validation.constraints.NotNull;

/**
 * Gives the course, or one of its modules, to a professor, in place of the one it had.
 *
 * @param moduleId the module of an integrated course, null for the course itself
 */
public record AssignProfessorCommand(@NotNull CourseId courseId, CourseModuleId moduleId, @NotNull ProfessorCode professorCode)
    implements Command<CourseAssignmentView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("COURSE", courseId);
    }

    @Override
    public Map<String, String> auditDetails() {
        return moduleId == null
            ? Map.of("professor", professorCode.value())
            : Map.of("professor", professorCode.value(), "module", moduleId.toString());
    }
}
