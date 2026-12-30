package com.alex.unijourneybackend.modules.degree_change.application.query.getsheet;

import java.util.UUID;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;

/** One of them, with what is needed to evaluate it. */
public record GetEvaluationSheetQuery(String professor, UUID id) implements Query<EvaluationSheet> {}
