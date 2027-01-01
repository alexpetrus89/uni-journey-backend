package com.alex.unijourneybackend.modules.institution.application.query.getnotices;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

@Service
public class GetNoticesOfTodayHandler implements QueryHandler<GetNoticesOfTodayQuery, List<Notice>> {

    private final InstitutionAdministration institution;

    public GetNoticesOfTodayHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public List<Notice> handle(GetNoticesOfTodayQuery query) {
        return institution.noticesOfToday();
    }
}
