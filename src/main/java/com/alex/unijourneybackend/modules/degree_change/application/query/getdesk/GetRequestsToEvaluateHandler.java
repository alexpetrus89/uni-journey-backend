package com.alex.unijourneybackend.modules.degree_change.application.query.getdesk;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.RequestToEvaluate;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeDesk;

@Service
public class GetRequestsToEvaluateHandler implements QueryHandler<GetRequestsToEvaluateQuery, List<RequestToEvaluate>> {

    private final DegreeChangeDesk desk;

    public GetRequestsToEvaluateHandler(DegreeChangeDesk desk) {
        this.desk = desk;
    }

    @Override
    public List<RequestToEvaluate> handle(GetRequestsToEvaluateQuery query) {
        return desk.list(query.professor());
    }
}
