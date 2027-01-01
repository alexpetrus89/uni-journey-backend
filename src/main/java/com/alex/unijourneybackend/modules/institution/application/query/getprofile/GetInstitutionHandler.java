package com.alex.unijourneybackend.modules.institution.application.query.getprofile;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionProfile;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;

@Service
public class GetInstitutionHandler implements QueryHandler<GetInstitutionQuery, InstitutionProfile> {

    private final InstitutionAdministration institution;

    public GetInstitutionHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public InstitutionProfile handle(GetInstitutionQuery query) {
        return institution.current();
    }
}
