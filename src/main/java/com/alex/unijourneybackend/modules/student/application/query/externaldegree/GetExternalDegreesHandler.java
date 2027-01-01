package com.alex.unijourneybackend.modules.student.application.query.externaldegree;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.student.application.readmodel.DeclaredDegreeView;
import com.alex.unijourneybackend.modules.student.application.service.DegreeDeclarations;

@Service
public class GetExternalDegreesHandler implements QueryHandler<GetExternalDegreesQuery, PageResult<DeclaredDegreeView>> {

    private final DegreeDeclarations declarations;

    public GetExternalDegreesHandler(DegreeDeclarations declarations) {
        this.declarations = declarations;
    }

    @Override
    public PageResult<DeclaredDegreeView> handle(GetExternalDegreesQuery query) {
        return declarations.all(query.page());
    }
}
