package com.alex.unijourneybackend.modules.degree_change.application.command.draft;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;

@Service
public class DraftDegreeChangeHandler implements CommandHandler<DraftDegreeChangeCommand, DegreeChangeView> {

    private final DegreeChangeService service;

    public DraftDegreeChangeHandler(DegreeChangeService service) {
        this.service = service;
    }

    @Override
    public DegreeChangeView handle(DraftDegreeChangeCommand command) {
        return service.draft(command.username(), command.form());
    }
}
