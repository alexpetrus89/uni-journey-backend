package com.alex.unijourneybackend.modules.examination_outcome.application.query.getappealoutcomes;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.AppealOutcomeResponse;

public record GetAppealOutcomesQuery(String username, Long appealId) implements Query<List<AppealOutcomeResponse>> {}
