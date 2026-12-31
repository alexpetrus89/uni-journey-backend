package com.alex.unijourneybackend.modules.institution.application.query.getnotices;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

@Service
public class GetNoticesHandler implements QueryHandler<GetNoticesQuery, List<Notice>> {

    private final InstitutionAdministration institution;

    public GetNoticesHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public List<Notice> handle(GetNoticesQuery query) {
        return institution.notices();
    }
}
