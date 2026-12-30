package com.alex.unijourneybackend.modules.degree_change.application.command.accept;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeDesk;

@Service
public class AcceptDegreeChangeHandler implements CommandHandler<AcceptDegreeChangeCommand, EvaluationSheet> {

    private final DegreeChangeDesk desk;

    public AcceptDegreeChangeHandler(DegreeChangeDesk desk) {
        this.desk = desk;
    }

    @Override
    public EvaluationSheet handle(AcceptDegreeChangeCommand command) {
        return desk.accept(command.professor(), command.id(), command.entryYear(), command.note(), command.recognitions());
    }
}
