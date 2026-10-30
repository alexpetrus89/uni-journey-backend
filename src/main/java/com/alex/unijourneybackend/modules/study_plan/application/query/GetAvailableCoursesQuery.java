package com.alex.unijourneybackend.modules.study_plan.application.query;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.study_plan.web.dto.response.StudyPlanResponse;


public record GetAvailableCoursesQuery(String username, String degreeCourseName) implements Query<List<StudyPlanResponse.CourseDto>> {}
