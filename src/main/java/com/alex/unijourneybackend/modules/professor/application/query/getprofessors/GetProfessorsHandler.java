package com.alex.unijourneybackend.modules.professor.application.query.getprofessors;

import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.professor.application.mapper.ProfessorMapper;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorView;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Professor profiles, each joined with its account (loaded in one query per page). */
@Component
public class GetProfessorsHandler implements QueryHandler<GetProfessorsQuery, PageResult<ProfessorView>> {

    private final ProfessorRepositoryPort port;
    private final AccountDirectory accounts;
    private final ProfessorMapper mapper;

    public GetProfessorsHandler(ProfessorRepositoryPort port, AccountDirectory accounts, ProfessorMapper mapper) {
        this.port = port;
        this.accounts = accounts;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<ProfessorView> handle(GetProfessorsQuery query) {
        PageResult<Professor> page = port.findAll(Objects.requireNonNull(query.pageQuery(), "pageQuery cannot be null"));
        Map<UserId, AccountSummary> byId = accounts.findAllById(page.content().stream().map(professor -> Objects.requireNonNull(professor).getId()).toList());
        return page.map(professor -> mapper.toResponse(professor,
            Objects.requireNonNull(byId.get(professor.getId()), () -> "Account of professor " + professor.getId() + " not found")));
    }


}
