package com.alex.unijourneybackend.modules.examination_outcome.application.query.getall;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.OutcomeView;

public record GetOutcomesQuery(String username) implements Query<List<OutcomeView>> {}
