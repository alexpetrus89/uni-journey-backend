package com.alex.unijourneybackend.modules.credit_recognition.application.query.getdesk;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditsToEvaluate;
import com.alex.unijourneybackend.modules.credit_recognition.application.service.CreditRecognitionDesk;

@Service
public class GetCreditDeskHandler implements QueryHandler<GetCreditDeskQuery, List<CreditsToEvaluate>> {

    private final CreditRecognitionDesk desk;

    public GetCreditDeskHandler(CreditRecognitionDesk desk) {
        this.desk = desk;
    }

    @Override
    public List<CreditsToEvaluate> handle(GetCreditDeskQuery query) {
        return desk.list(query.professor());
    }
}
