package com.alex.unijourneybackend.modules.degree_change.application.command.detach;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;

@Service
public class DetachDegreeChangeFileHandler implements CommandHandler<DetachDegreeChangeFileCommand, DegreeChangeView> {

    private final DegreeChangeService service;

    public DetachDegreeChangeFileHandler(DegreeChangeService service) {
        this.service = service;
    }

    @Override
    public DegreeChangeView handle(DetachDegreeChangeFileCommand command) {
        return service.detach(command.username(), command.id(), command.attachment());
    }
}
