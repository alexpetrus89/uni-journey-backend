package com.alex.unijourneybackend.modules.course.application.query.getassignments;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentView;

/** The courses of a degree course with who teaches them, for the administrator. */
public record GetCourseAssignmentsQuery(String degreeCourseName) implements Query<List<CourseAssignmentView>> {}
