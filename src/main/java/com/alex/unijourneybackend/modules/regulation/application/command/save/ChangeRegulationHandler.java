package com.alex.unijourneybackend.modules.regulation.application.command.save;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;
import com.alex.unijourneybackend.modules.regulation.application.service.RegulationAdministration;

@Service
public class ChangeRegulationHandler implements CommandHandler<ChangeRegulationCommand, List<RegulationView>> {

    private final RegulationAdministration regulations;

    public ChangeRegulationHandler(RegulationAdministration regulations) {
        this.regulations = regulations;
    }

    @Override
    public List<RegulationView> handle(ChangeRegulationCommand command) {
        return regulations.change(command.regulation(), command.version());
    }
}
