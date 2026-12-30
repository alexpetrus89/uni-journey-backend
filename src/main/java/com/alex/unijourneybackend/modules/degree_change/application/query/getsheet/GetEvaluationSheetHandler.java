package com.alex.unijourneybackend.modules.degree_change.application.query.getsheet;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeDesk;

@Service
public class GetEvaluationSheetHandler implements QueryHandler<GetEvaluationSheetQuery, EvaluationSheet> {

    private final DegreeChangeDesk desk;

    public GetEvaluationSheetHandler(DegreeChangeDesk desk) {
        this.desk = desk;
    }

    @Override
    public EvaluationSheet handle(GetEvaluationSheetQuery query) {
        return desk.sheet(query.professor(), query.id());
    }
}
