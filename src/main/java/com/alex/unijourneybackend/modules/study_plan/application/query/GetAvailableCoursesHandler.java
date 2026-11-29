package com.alex.unijourneybackend.modules.study_plan.application.query;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.study_plan.application.service.StudyPlanQueryService;
import com.alex.unijourneybackend.modules.study_plan.web.dto.response.StudyPlanResponse;

public class GetAvailableCoursesHandler
    implements QueryHandler<GetAvailableCoursesQuery, List<StudyPlanResponse.CourseDto>> {

    private final StudyPlanQueryService service;

    public GetAvailableCoursesHandler(StudyPlanQueryService service) { this.service = service; }
    @Override
    public List<StudyPlanResponse.CourseDto> handle(GetAvailableCoursesQuery q) {
        return service.getAvailableCourses(q);
    }


}
