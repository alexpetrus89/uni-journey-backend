package com.alex.unijourneybackend.modules.credit_recognition.application.query.getmine;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditRecognitionView;

/** The files on the credits already earned of the signed-in student. */
public record GetMyCreditRecognitionsQuery(String username) implements Query<List<CreditRecognitionView>> {}
