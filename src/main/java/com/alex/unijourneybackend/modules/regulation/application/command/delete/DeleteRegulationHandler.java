package com.alex.unijourneybackend.modules.regulation.application.command.delete;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;
import com.alex.unijourneybackend.modules.regulation.application.service.RegulationAdministration;

@Service
public class DeleteRegulationHandler implements CommandHandler<DeleteRegulationCommand, List<RegulationView>> {

    private final RegulationAdministration regulations;

    public DeleteRegulationHandler(RegulationAdministration regulations) {
        this.regulations = regulations;
    }

    @Override
    public List<RegulationView> handle(DeleteRegulationCommand command) {
        return regulations.delete(command.firstYear());
    }
}
