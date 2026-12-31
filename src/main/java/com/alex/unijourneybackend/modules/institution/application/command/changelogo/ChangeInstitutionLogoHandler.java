package com.alex.unijourneybackend.modules.institution.application.command.changelogo;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;

@Service
public class ChangeInstitutionLogoHandler implements CommandHandler<ChangeInstitutionLogoCommand, InstitutionSettings> {

    private final InstitutionAdministration institution;

    public ChangeInstitutionLogoHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public InstitutionSettings handle(ChangeInstitutionLogoCommand command) {
        return institution.changeLogo(command.content());
    }
}
