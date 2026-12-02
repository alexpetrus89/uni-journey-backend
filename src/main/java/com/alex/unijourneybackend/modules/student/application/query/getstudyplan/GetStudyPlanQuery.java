package com.alex.unijourneybackend.modules.student.application.query.getstudyplan;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;

public record GetStudyPlanQuery(String username) implements Query<StudyPlanView> {}
