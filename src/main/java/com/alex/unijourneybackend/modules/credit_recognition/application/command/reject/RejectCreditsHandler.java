package com.alex.unijourneybackend.modules.credit_recognition.application.command.reject;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;
import com.alex.unijourneybackend.modules.credit_recognition.application.service.CreditRecognitionDesk;

@Service
public class RejectCreditsHandler implements CommandHandler<RejectCreditsCommand, CreditSheet> {

    private final CreditRecognitionDesk desk;

    public RejectCreditsHandler(CreditRecognitionDesk desk) {
        this.desk = desk;
    }

    @Override
    public CreditSheet handle(RejectCreditsCommand command) {
        return desk.reject(command.professor(), command.id(), command.reasons());
    }
}
