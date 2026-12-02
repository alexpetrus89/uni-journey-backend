package com.alex.unijourneybackend.modules.study_plan.application.query.getstudyplan;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.study_plan.application.service.StudyPlanQueryService;

@Service
public class GetStudyPlanHandler implements QueryHandler<GetStudyPlanQuery, StudyPlanView> {

    private final StudyPlanQueryService service;

    public GetStudyPlanHandler(StudyPlanQueryService service) {
        this.service = service;
    }

    @Override
    public StudyPlanView handle(GetStudyPlanQuery query) {
        return service.getStudyPlan(query);
    }
}
