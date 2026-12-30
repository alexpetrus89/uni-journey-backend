package com.alex.unijourneybackend.modules.degree_change.application.command.attach;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;

@Service
public class AttachDegreeChangeFileHandler implements CommandHandler<AttachDegreeChangeFileCommand, DegreeChangeView> {

    private final DegreeChangeService service;

    public AttachDegreeChangeFileHandler(DegreeChangeService service) {
        this.service = service;
    }

    @Override
    public DegreeChangeView handle(AttachDegreeChangeFileCommand command) {
        return service.attach(command.username(), command.id(), command.fileName(), command.content());
    }
}
