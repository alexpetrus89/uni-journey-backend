package com.alex.unijourneybackend.modules.credit_recognition.application.query.getsheet;

import java.util.UUID;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;

/** A file with the exams passed before and the new study plan. */
public record GetCreditSheetQuery(String professor, UUID id) implements Query<CreditSheet> {}
