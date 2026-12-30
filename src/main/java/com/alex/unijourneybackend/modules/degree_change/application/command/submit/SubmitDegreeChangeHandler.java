package com.alex.unijourneybackend.modules.degree_change.application.command.submit;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;

@Service
public class SubmitDegreeChangeHandler implements CommandHandler<SubmitDegreeChangeCommand, DegreeChangeView> {

    private final DegreeChangeService service;

    public SubmitDegreeChangeHandler(DegreeChangeService service) {
        this.service = service;
    }

    @Override
    public DegreeChangeView handle(SubmitDegreeChangeCommand command) {
        return service.submit(command.username(), command.id());
    }
}
