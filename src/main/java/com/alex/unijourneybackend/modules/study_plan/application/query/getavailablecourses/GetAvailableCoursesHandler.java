package com.alex.unijourneybackend.modules.study_plan.application.query.getavailablecourses;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanCourseView;
import com.alex.unijourneybackend.modules.study_plan.application.service.StudyPlanQueryService;

@Service
public class GetAvailableCoursesHandler implements QueryHandler<GetAvailableCoursesQuery, List<StudyPlanCourseView>> {

    private final StudyPlanQueryService service;

    public GetAvailableCoursesHandler(StudyPlanQueryService service) {
        this.service = service;
    }

    @Override
    public List<StudyPlanCourseView> handle(GetAvailableCoursesQuery query) {
        return service.getAvailableCourses(query);
    }
}
