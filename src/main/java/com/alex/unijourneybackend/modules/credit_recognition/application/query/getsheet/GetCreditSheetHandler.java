package com.alex.unijourneybackend.modules.credit_recognition.application.query.getsheet;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;
import com.alex.unijourneybackend.modules.credit_recognition.application.service.CreditRecognitionDesk;

@Service
public class GetCreditSheetHandler implements QueryHandler<GetCreditSheetQuery, CreditSheet> {

    private final CreditRecognitionDesk desk;

    public GetCreditSheetHandler(CreditRecognitionDesk desk) {
        this.desk = desk;
    }

    @Override
    public CreditSheet handle(GetCreditSheetQuery query) {
        return desk.sheet(query.professor(), query.id());
    }
}
