package com.alex.unijourneybackend.modules.regulation.application.query.list;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;
import com.alex.unijourneybackend.modules.regulation.application.service.RegulationAdministration;

@Service
public class GetRegulationsHandler implements QueryHandler<GetRegulationsQuery, List<RegulationView>> {

    private final RegulationAdministration regulations;

    public GetRegulationsHandler(RegulationAdministration regulations) {
        this.regulations = regulations;
    }

    @Override
    public List<RegulationView> handle(GetRegulationsQuery query) {
        return regulations.list();
    }
}
