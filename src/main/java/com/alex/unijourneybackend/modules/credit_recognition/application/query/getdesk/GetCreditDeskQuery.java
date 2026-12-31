package com.alex.unijourneybackend.modules.credit_recognition.application.query.getdesk;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditsToEvaluate;

/** The credits to evaluate, and those evaluated, for the degree courses entrusted to the professor. */
public record GetCreditDeskQuery(String professor) implements Query<List<CreditsToEvaluate>> {}
