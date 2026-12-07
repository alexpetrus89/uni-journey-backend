package com.alex.unijourneybackend.modules.student.application.command.swap;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;

public record SwapCourseCommand(
    String username,
    String courseToRemove,
    String degreeCourseOfCourseToRemove,
    String courseToAdd,
    String degreeCourseOfCourseToAdd
) implements Command<StudyPlanView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("STUDY_PLAN", username);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("removed", String.valueOf(courseToRemove), "added", String.valueOf(courseToAdd));
    }
}
