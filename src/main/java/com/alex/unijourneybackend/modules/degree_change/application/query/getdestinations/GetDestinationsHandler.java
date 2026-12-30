package com.alex.unijourneybackend.modules.degree_change.application.query.getdestinations;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DestinationView;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;

@Service
public class GetDestinationsHandler implements QueryHandler<GetDestinationsQuery, List<DestinationView>> {

    private final DegreeChangeService service;

    public GetDestinationsHandler(DegreeChangeService service) {
        this.service = service;
    }

    @Override
    public List<DestinationView> handle(GetDestinationsQuery query) {
        return service.destinations(query.username());
    }
}
