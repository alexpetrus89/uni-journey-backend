package com.alex.unijourneybackend.modules.credit_recognition.application.command.recognize;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;
import com.alex.unijourneybackend.modules.credit_recognition.application.service.CreditRecognitionDesk;

@Service
public class RecognizeCreditsHandler implements CommandHandler<RecognizeCreditsCommand, CreditSheet> {

    private final CreditRecognitionDesk desk;

    public RecognizeCreditsHandler(CreditRecognitionDesk desk) {
        this.desk = desk;
    }

    @Override
    public CreditSheet handle(RecognizeCreditsCommand command) {
        return desk.recognize(command.professor(), command.id(), command.note(), command.recognitions());
    }
}
