package com.alex.unijourneybackend.modules.professor.application.query.getprofessors;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.application.bus.query.Query;

import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorView;

public record GetProfessorsQuery(PageQuery pageQuery) implements Query<PageResult<ProfessorView>> {}
