package com.alex.unijourneybackend.modules.course.application.query.getprofessorcourses;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.application.readmodel.TeachingCourseView;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

@Service
public class GetProfessorCoursesHandler implements QueryHandler<GetProfessorCoursesQuery, List<TeachingCourseView>> {

    private final CourseRepositoryPort coursePort;
    private final ProfessorRepositoryPort professorPort;
    private final DegreeCourseRepositoryPort degreeCoursePort;

    public GetProfessorCoursesHandler(
        CourseRepositoryPort coursePort,
        ProfessorRepositoryPort professorPort,
        DegreeCourseRepositoryPort degreeCoursePort
    ) {
        this.coursePort = coursePort;
        this.professorPort = professorPort;
        this.degreeCoursePort = degreeCoursePort;
    }

    @Override
    @SuppressWarnings("null") // falso positivo di Eclipse sui method reference del Comparator
    @Transactional(readOnly = true)
    public List<TeachingCourseView> handle(GetProfessorCoursesQuery query) {
        Professor professor = professorPort
            .findByUsername(Objects.requireNonNull(query.username(), "username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Professor with username '%s' not found.".formatted(query.username())));

        ProfessorCode code = Objects.requireNonNull(professor.getProfessorCode());
        Map<DegreeCourseId, String> degreeNames = new HashMap<>();
        return coursePort
            .findByProfessorCode(code)
            .content()
            .stream()
            .sorted(Comparator.comparing((Course course) -> Objects.requireNonNull(course).getYearOfStudy()).thenComparing(course -> Objects.requireNonNull(course).getName()))
            .flatMap(c -> {
                String degreeName = degreeNames.computeIfAbsent(c.getDegreeCourseId(), id -> degreeCoursePort
                    .findById(Objects.requireNonNull(id))
                    .map(d -> Objects.requireNonNull(d).getName())
                    .orElse(null));
                // an integrated course is examined module by module: one item per module taught
                if (c.isIntegrated())
                    return c.modulesTaughtBy(code).stream().map(m -> new TeachingCourseView(
                        c.getId().toString(), c.getName(), m.cfu(), c.getYearOfStudy(), degreeName,
                        m.id().toString(), m.name(), c.getCfu()));
                return Stream.of(new TeachingCourseView(c.getId().toString(), c.getName(), c.getCfu(), c.getYearOfStudy(), degreeName));
            })
            .toList();
    }


}
