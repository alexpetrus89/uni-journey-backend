package com.alex.unijourneybackend.modules.degree_change.application.query.getdesk;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.RequestToEvaluate;

/** The requests for the degree courses the professor looks after. */
public record GetRequestsToEvaluateQuery(String professor) implements Query<List<RequestToEvaluate>> {}
