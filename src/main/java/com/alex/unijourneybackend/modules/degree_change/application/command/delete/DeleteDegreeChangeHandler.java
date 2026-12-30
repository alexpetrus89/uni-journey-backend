package com.alex.unijourneybackend.modules.degree_change.application.command.delete;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;

@Service
public class DeleteDegreeChangeHandler implements CommandHandler<DeleteDegreeChangeCommand, Void> {

    private final DegreeChangeService service;

    public DeleteDegreeChangeHandler(DegreeChangeService service) {
        this.service = service;
    }

    @Override
    public Void handle(DeleteDegreeChangeCommand command) {
        service.delete(command.username(), command.id());
        return null;
    }
}
