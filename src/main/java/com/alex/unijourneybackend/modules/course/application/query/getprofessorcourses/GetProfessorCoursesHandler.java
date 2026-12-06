package com.alex.unijourneybackend.modules.course.application.query.getprofessorcourses;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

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

        Map<DegreeCourseId, String> degreeNames = new HashMap<>();
        return coursePort
            .findByProfessorCode(Objects.requireNonNull(professor.getProfessorCode()))
            .content()
            .stream()
            .sorted(Comparator.comparing((Course course) -> Objects.requireNonNull(course).getYearOfStudy()).thenComparing(course -> Objects.requireNonNull(course).getName()))
            .map(c -> new TeachingCourseView(
                c.getId().toString(),
                c.getName(),
                c.getCfu(),
                c.getYearOfStudy(),
                degreeNames.computeIfAbsent(c.getDegreeCourseId(), id -> degreeCoursePort
                    .findById(Objects.requireNonNull(id))
                    .map(d -> Objects.requireNonNull(d).getName())
                    .orElse(null))))
            .toList();
    }


}
