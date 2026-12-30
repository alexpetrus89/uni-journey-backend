package com.alex.unijourneybackend.modules.degree_change.application.command.reject;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeDesk;

@Service
public class RejectDegreeChangeHandler implements CommandHandler<RejectDegreeChangeCommand, EvaluationSheet> {

    private final DegreeChangeDesk desk;

    public RejectDegreeChangeHandler(DegreeChangeDesk desk) {
        this.desk = desk;
    }

    @Override
    public EvaluationSheet handle(RejectDegreeChangeCommand command) {
        return desk.reject(command.professor(), command.id(), command.reasons());
    }
}
