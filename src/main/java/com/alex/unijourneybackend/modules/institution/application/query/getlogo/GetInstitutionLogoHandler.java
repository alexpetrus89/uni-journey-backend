package com.alex.unijourneybackend.modules.institution.application.query.getlogo;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionLogo;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;

@Service
public class GetInstitutionLogoHandler implements QueryHandler<GetInstitutionLogoQuery, Optional<InstitutionLogo>> {

    private final InstitutionAdministration institution;

    public GetInstitutionLogoHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public Optional<InstitutionLogo> handle(GetInstitutionLogoQuery query) {
        return institution.logo();
    }
}
