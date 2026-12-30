package com.alex.unijourneybackend.modules.prerequisite.application.command.add;

import java.util.List;
import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;

import jakarta.validation.constraints.NotNull;

/** From now on the exam of the course can be booked only with the prerequisite in the booklet. */
public record AddPrerequisiteCommand(@NotNull CourseId courseId, @NotNull CourseId prerequisiteId)
    implements Command<List<CoursePrerequisitesView>>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("COURSE", courseId);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("prerequisite", prerequisiteId.toString());
    }
}
