package com.alex.unijourneybackend.modules.student.application.query.getelectives;

import java.util.List;
import java.util.UUID;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanCourseView;

/**
 * The courses that can fill an elective slot of the student's plan.
 *
 * @param degreeCourse where to look for a free choice; null: the student's own degree course
 */
public record GetElectivesQuery(String username, UUID slotId, String degreeCourse) implements Query<List<StudyPlanCourseView>> {}
