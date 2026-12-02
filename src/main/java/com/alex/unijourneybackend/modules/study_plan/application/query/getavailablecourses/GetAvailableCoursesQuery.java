package com.alex.unijourneybackend.modules.study_plan.application.query.getavailablecourses;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanCourseView;

/**
 * Courses of {@code degreeCourseName} the student could add to the plan.
 *
 * @param replacing             name of the plan course being replaced, or null when just browsing
 * @param replacingDegreeCourse its degree course (course names are unique only within a degree course)
 */
public record GetAvailableCoursesQuery(
    String username,
    String degreeCourseName,
    String replacing,
    String replacingDegreeCourse
) implements Query<List<StudyPlanCourseView>> {}
