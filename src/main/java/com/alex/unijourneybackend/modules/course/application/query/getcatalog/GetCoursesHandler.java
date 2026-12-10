package com.alex.unijourneybackend.modules.course.application.query.getcatalog;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.application.readmodel.CatalogCourseView;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

@Service
public class GetCoursesHandler implements QueryHandler<GetCoursesQuery, PageResult<CatalogCourseView>> {

    private final CourseRepositoryPort port;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final ProfessorRepositoryPort professorPort;

    private final AccountDirectory accounts;

    public GetCoursesHandler(
        CourseRepositoryPort port,
        DegreeCourseRepositoryPort degreeCoursePort,
        ProfessorRepositoryPort professorPort,
        AccountDirectory accounts
    ) {
        this.accounts = accounts;
        this.port = port;
        this.degreeCoursePort = degreeCoursePort;
        this.professorPort = professorPort;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<CatalogCourseView> handle(GetCoursesQuery query) {
        PageQuery page = Objects.requireNonNull(query.pageQuery(), "pageQuery must not be null");
        String name = Objects.requireNonNull(query.name(), "name must not be null");

        DegreeCourse degreeCourse = degreeCoursePort
            .findByName(name)
            .orElseThrow(() -> new NoSuchElementException("Degree course not found"));

        PageResult<Course> result = port.findByDegreeCourseId(page, Objects.requireNonNull(degreeCourse.getId()));

        Map<ProfessorCode, Optional<CatalogCourseView.Professor>> professors = new HashMap<>();
        List<CatalogCourseView> views = result.content().stream()
            .map(c -> new CatalogCourseView(
                c.getName(),
                c.getType().name(),
                c.getCfu(),
                c.getYearOfStudy(),
                c.isMandatoryCourse(),
                degreeCourse.getName(),
                publicProfessor(c.getProfessorCode(), professors),
                c.getModules().stream()
                    .map(m -> new CatalogCourseView.Module(m.name(), m.cfu(), publicProfessor(m.professorCode(), professors)))
                    .toList()))
            .toList();
        return new PageResult<>(views, result.totalElements());
    }

    /** Public endpoint: only the professor's name is exposed. */
    private CatalogCourseView.Professor publicProfessor(ProfessorCode code, Map<ProfessorCode, Optional<CatalogCourseView.Professor>> cache) {
        if (code == null) return null;
        return cache.computeIfAbsent(code, c -> professorPort
                .findByProfessorCode(Objects.requireNonNull(c, "Professor code must not be null"))
                .flatMap(p -> accounts.findById(p.getId()))
                .map(a -> new CatalogCourseView.Professor(a.firstName(), a.lastName())))
            .orElse(null);
    }
}
