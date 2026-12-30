package com.alex.unijourneybackend.modules.degree_change.application.command.edit;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;

@Service
public class EditDegreeChangeHandler implements CommandHandler<EditDegreeChangeCommand, DegreeChangeView> {

    private final DegreeChangeService service;

    public EditDegreeChangeHandler(DegreeChangeService service) {
        this.service = service;
    }

    @Override
    public DegreeChangeView handle(EditDegreeChangeCommand command) {
        return service.edit(command.username(), command.id(), command.form());
    }
}
