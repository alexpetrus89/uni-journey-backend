package com.alex.unijourneybackend.modules.credit_recognition.application.query.getmine;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditRecognitionView;
import com.alex.unijourneybackend.modules.credit_recognition.application.service.CreditRecognitionService;

@Service
public class GetMyCreditRecognitionsHandler implements QueryHandler<GetMyCreditRecognitionsQuery, List<CreditRecognitionView>> {

    private final CreditRecognitionService files;

    public GetMyCreditRecognitionsHandler(CreditRecognitionService files) {
        this.files = files;
    }

    @Override
    public List<CreditRecognitionView> handle(GetMyCreditRecognitionsQuery query) {
        return files.mine(query.username());
    }
}
