package com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeal;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;

/** A single appeal managed by the authenticated professor. */
public record GetProfessorAppealQuery(String username, Long appealId) implements Query<AppealView> {}
