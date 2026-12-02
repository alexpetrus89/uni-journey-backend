package com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeals;

import java.util.Objects;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;

/** One page of the authenticated professor's appeals, filtered server-side. */
public record GetProfessorAppealsQuery(String username, ProfessorAppealFilter filter, PageQuery page)
    implements Query<PageResult<AppealView>> {

    public GetProfessorAppealsQuery {
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(filter, "filter must not be null");
        Objects.requireNonNull(page, "page must not be null");
    }


}
