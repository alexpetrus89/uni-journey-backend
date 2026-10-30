package com.alex.unijourneybackend.modules.professor.application.query.getprofessors;

import java.util.Objects;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.application.query.getpaged.AbstractGetPagedApplicationService;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.professor.application.mapper.ProfessorMapper;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.web.dto.ProfessorResponse;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;

@Component
public class GetProfessorsHandler
    extends AbstractGetPagedApplicationService<Professor, ProfessorResponse>
    implements QueryHandler<GetProfessorsQuery, PageResult<ProfessorResponse>> {

    private final ProfessorRepositoryPort port;
    private final ProfessorMapper mapper;

    public GetProfessorsHandler(
        ProfessorRepositoryPort port,
        ProfessorMapper mapper
    ) {
        this.port = port;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<ProfessorResponse> handle(GetProfessorsQuery query) {
        return getPaged(query.pageQuery());
    }

    @Override
    protected PageResult<Professor> findAll(PageQuery pageQuery) {
        return port.findAll(Objects.requireNonNull(pageQuery));
    }

    @Override
    protected ProfessorResponse toResponse(Professor professor) {
        return mapper.toResponse(professor);
    }


}
