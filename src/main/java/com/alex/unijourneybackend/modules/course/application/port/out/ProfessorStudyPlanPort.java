package com.alex.unijourneybackend.modules.course.application.port.out;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

/**
 * Study plans as seen by the course module, for the conflict-of-interest rule on teaching
 * assignments. Implemented by the student module (which depends on courses, not the other way round).
 */
public interface ProfessorStudyPlanPort {

    /**
     * True if the account of the professor with {@code professorCode} is also a student whose study
     * plan contains {@code courseId}.
     */
    boolean isInOwnStudyPlan(ProfessorCode professorCode, CourseId courseId);
}
