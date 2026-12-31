package com.alex.unijourneybackend.modules.institution.application.query.getsettings;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;

@Service
public class GetInstitutionSettingsHandler implements QueryHandler<GetInstitutionSettingsQuery, InstitutionSettings> {

    private final InstitutionAdministration institution;

    public GetInstitutionSettingsHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public InstitutionSettings handle(GetInstitutionSettingsQuery query) {
        return institution.settings();
    }
}
