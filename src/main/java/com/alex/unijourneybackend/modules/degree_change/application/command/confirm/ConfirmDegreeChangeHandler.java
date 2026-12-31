package com.alex.unijourneybackend.modules.degree_change.application.command.confirm;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeMove;

@Service
public class ConfirmDegreeChangeHandler implements CommandHandler<ConfirmDegreeChangeCommand, DegreeChangeView> {

    private final DegreeChangeMove service;

    public ConfirmDegreeChangeHandler(DegreeChangeMove service) {
        this.service = service;
    }

    @Override
    public DegreeChangeView handle(ConfirmDegreeChangeCommand command) {
        return service.confirm(command.username(), command.id());
    }
}
