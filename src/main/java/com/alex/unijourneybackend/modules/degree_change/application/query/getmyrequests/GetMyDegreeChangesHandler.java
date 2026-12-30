package com.alex.unijourneybackend.modules.degree_change.application.query.getmyrequests;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.MyDegreeChanges;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;

@Service
public class GetMyDegreeChangesHandler implements QueryHandler<GetMyDegreeChangesQuery, MyDegreeChanges> {

    private final DegreeChangeService service;

    public GetMyDegreeChangesHandler(DegreeChangeService service) {
        this.service = service;
    }

    @Override
    public MyDegreeChanges handle(GetMyDegreeChangesQuery query) {
        return service.mine(query.username());
    }
}
