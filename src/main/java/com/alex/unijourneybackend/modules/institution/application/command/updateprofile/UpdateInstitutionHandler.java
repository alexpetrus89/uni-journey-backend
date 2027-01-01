package com.alex.unijourneybackend.modules.institution.application.command.updateprofile;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;

@Service
public class UpdateInstitutionHandler implements CommandHandler<UpdateInstitutionCommand, InstitutionSettings> {

    private final InstitutionAdministration institution;

    public UpdateInstitutionHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public InstitutionSettings handle(UpdateInstitutionCommand command) {
        return institution.update(command.institution(), command.version());
    }
}
