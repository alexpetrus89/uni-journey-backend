package com.alex.unijourneybackend.modules.degree_change.application.query.getdestinations;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DestinationView;

/** The degree courses the student may ask to move to. */
public record GetDestinationsQuery(String username) implements Query<List<DestinationView>> {}
