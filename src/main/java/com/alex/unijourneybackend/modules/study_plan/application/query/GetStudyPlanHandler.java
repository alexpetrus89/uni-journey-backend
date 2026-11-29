package com.alex.unijourneybackend.modules.study_plan.application.query;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.study_plan.application.service.StudyPlanQueryService;
import com.alex.unijourneybackend.modules.study_plan.web.dto.response.StudyPlanResponse;

@Service
public class GetStudyPlanHandler implements QueryHandler<GetStudyPlanQuery, StudyPlanResponse> {

    private final StudyPlanQueryService service;

    public GetStudyPlanHandler(StudyPlanQueryService service) {
        this.service = service;
    }

    @Override
    public StudyPlanResponse handle(GetStudyPlanQuery q) { return service.getStudyPlan(q); }


}
