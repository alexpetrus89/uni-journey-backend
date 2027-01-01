package com.alex.unijourneybackend.modules.student.application.query.externaldegree;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.student.application.readmodel.DeclaredDegreeView;

/** The degrees declared by the students, those waiting first. */
public record GetExternalDegreesQuery(PageQuery page) implements Query<PageResult<DeclaredDegreeView>> {}
