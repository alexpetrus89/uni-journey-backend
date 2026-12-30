package com.alex.unijourneybackend.modules.prerequisite.application.query.getprerequisites;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;

/** The courses of a degree course with their prerequisites, for the administrator. */
public record GetPrerequisitesQuery(String degreeCourseName) implements Query<List<CoursePrerequisitesView>> {}
