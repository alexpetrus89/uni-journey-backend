package com.alex.unijourneybackend.modules.study_plan.application.query;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanView;

public record GetStudyPlanQuery(String username) implements Query<StudyPlanView> {}
