package com.alex.unijourneybackend.modules.course.application.query.degree_course;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.web.dto.CourseDto;
import com.alex.unijourneybackend.modules.course.web.dto.CourseProfessorDto;
import com.alex.unijourneybackend.modules.course.web.mapper.CourseMapper;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.web.dto.DegreeCourseDto;
import com.alex.unijourneybackend.modules.degree_course.web.mapper.DegreeCourseMapper;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

@Service
public class GetCoursesHandler
    implements QueryHandler<GetCoursesQuery, PageResult<CourseDto>> {

    private final CourseRepositoryPort port;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final ProfessorRepositoryPort professorPort;

    public GetCoursesHandler(
        CourseRepositoryPort port,
        DegreeCourseRepositoryPort degreeCoursePort,
        ProfessorRepositoryPort professorPort
    ) {
        this.port = port;
        this.degreeCoursePort = degreeCoursePort;
        this.professorPort = professorPort;
    }

    @Override
    public PageResult<CourseDto> handle(GetCoursesQuery query) {

        PageQuery page = Objects.requireNonNull(query.pageQuery(), "pageQuery must not be null");
        String name = Objects.requireNonNull(query.name(), "name must not be null");

        DegreeCourse degreeCourse = degreeCoursePort
            .findByName(name)
            .orElseThrow(() -> new  NoSuchElementException("Degree course not found"));

        DegreeCourseDto degreeCourseDto = DegreeCourseMapper.toDto(degreeCourse);

        PageResult<Course> result = port.findByDegreeCourseId(page, Objects.requireNonNull(degreeCourse.getId()));

        Map<ProfessorCode, Optional<CourseProfessorDto>> professors = new HashMap<>();

        List<CourseDto> dtos = result
            .content()
            .stream()
            .map(c -> CourseMapper.toDto(c, publicProfessor(c.getProfessorCode(), professors), degreeCourseDto))
            .toList();

        return new PageResult<>(dtos, result.totalElements());
    }

    /** Endpoint pubblico: del docente si espongono solo nome e cognome. */
    private CourseProfessorDto publicProfessor(ProfessorCode code, Map<ProfessorCode, Optional<CourseProfessorDto>> cache) {
        if (code == null) return null;
        return cache.computeIfAbsent(code, c -> professorPort
                .findByProfessorCode(Objects.requireNonNull(c, "Professor code must not be null"))
                .map(p -> new CourseProfessorDto(p.getFirstName(), p.getLastName())))
            .orElse(null);
    }


}
