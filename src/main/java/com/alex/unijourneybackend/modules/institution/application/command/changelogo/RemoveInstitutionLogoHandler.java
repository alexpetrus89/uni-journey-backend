package com.alex.unijourneybackend.modules.institution.application.command.changelogo;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;

@Service
public class RemoveInstitutionLogoHandler implements CommandHandler<RemoveInstitutionLogoCommand, InstitutionSettings> {

    private final InstitutionAdministration institution;

    public RemoveInstitutionLogoHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public InstitutionSettings handle(RemoveInstitutionLogoCommand command) {
        return institution.removeLogo();
    }
}
