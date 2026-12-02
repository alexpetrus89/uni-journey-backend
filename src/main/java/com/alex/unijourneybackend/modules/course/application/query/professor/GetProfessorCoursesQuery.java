package com.alex.unijourneybackend.modules.course.application.query.professor;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.course.application.readmodel.TeachingCourseView;

public record GetProfessorCoursesQuery(String username) implements Query<List<TeachingCourseView>> {}
