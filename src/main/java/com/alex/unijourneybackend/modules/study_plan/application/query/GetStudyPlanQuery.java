package com.alex.unijourneybackend.modules.study_plan.application.query;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.study_plan.web.dto.response.StudyPlanResponse;


public record GetStudyPlanQuery(String username) implements Query<StudyPlanResponse> {}
