package com.alex.unijourneybackend.modules.student.application.query.getstudents;

import com.alex.unijourneybackend.modules.student.application.readmodel.StudentView;
import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;

public record GetStudentsQuery(PageQuery pageQuery) implements Query<PageResult<StudentView>> {}
