package com.alex.unijourneybackend.modules.regulation.application.query.list;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;

/** All the regulations, from the last to the first. */
public record GetRegulationsQuery() implements Query<List<RegulationView>> {}
