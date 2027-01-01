package com.alex.unijourneybackend.modules.student.application.query.externaldegree;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.student.application.readmodel.MyExternalDegree;
import com.alex.unijourneybackend.modules.student.application.service.DegreeDeclarations;

@Service
public class GetMyExternalDegreeHandler implements QueryHandler<GetMyExternalDegreeQuery, MyExternalDegree> {

    private final DegreeDeclarations declarations;

    public GetMyExternalDegreeHandler(DegreeDeclarations declarations) {
        this.declarations = declarations;
    }

    @Override
    public MyExternalDegree handle(GetMyExternalDegreeQuery query) {
        return declarations.mine(query.username());
    }
}
