package com.alex.unijourneybackend.modules.course.application.query.degree_course;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.course.web.dto.CourseDto;

public record GetCoursesQuery(PageQuery pageQuery, String name) implements Query<PageResult<CourseDto>> {}
