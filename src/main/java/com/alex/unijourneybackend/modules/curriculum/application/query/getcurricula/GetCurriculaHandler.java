package com.alex.unijourneybackend.modules.curriculum.application.query.getcurricula;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.application.port.out.CurriculumRepositoryPort;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumView;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.curriculum.domain.model.PublishedCurriculum;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;

@Service
public class GetCurriculaHandler implements QueryHandler<GetCurriculaQuery, List<CurriculumView>> {

    private static final Comparator<CurriculumView.Course> PLAN_ORDER = Comparator
        .comparingInt((CurriculumView.Course course) -> course.yearOfStudy())
        .thenComparingInt(course -> course.semester())
        .thenComparing(course -> course.name());

    private final CurriculumRepositoryPort port;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final CourseRepositoryPort courses;

    public GetCurriculaHandler(CurriculumRepositoryPort port, DegreeCourseRepositoryPort degreeCourses, CourseRepositoryPort courses) {
        this.port = port;
        this.degreeCourses = degreeCourses;
        this.courses = courses;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CurriculumView> handle(GetCurriculaQuery query) {
        DegreeCourse degreeCourse = degreeCourses.findByName(Objects.requireNonNull(query.degreeCourse()))
            .orElseThrow(() -> new NoSuchElementException("Degree course not found: " + query.degreeCourse()));
        List<Curriculum> curricula = port.findByDegreeCourse(degreeCourse.getId()).stream()
            .filter(PublishedCurriculum::isOffered)
            .map(PublishedCurriculum::curriculum)
            .toList();

        Set<CourseId> ids = new HashSet<>();
        curricula.forEach(curriculum -> Stream.concat(
            curriculum.courses().stream().map(course -> course.courseId()),
            curriculum.slots().stream().flatMap(slot -> slot.options().stream())).forEach(ids::add));
        Map<CourseId, Course> found = courses.findAllByIds(ids);
        return curricula.stream().map(curriculum -> view(curriculum, found)).toList();
    }

    private static CurriculumView view(Curriculum curriculum, Map<CourseId, Course> found) {
        List<CurriculumView.Course> courses = curriculum.courses().stream()
            .map(planned -> view(found.get(planned.courseId()), planned.yearOfStudy()))
            .sorted(PLAN_ORDER)
            .toList();
        List<CurriculumView.Slot> slots = curriculum.slots().stream()
            .map(slot -> new CurriculumView.Slot(slot.yearOfStudy(), slot.semester(), slot.cfu(),
                slot.options().stream().map(id -> found.get(id).getName()).sorted().toList()))
            .toList();
        int cfu = courses.stream().mapToInt(course -> course.cfu()).sum() + slots.stream().mapToInt(slot -> slot.cfu()).sum();
        return new CurriculumView(curriculum.name(), curriculum.description(), cfu, courses, slots);
    }

    private static CurriculumView.Course view(Course course, Integer yearOfStudy) {
        return new CurriculumView.Course(
            course.getName(),
            course.getCfu(),
            yearOfStudy != null ? yearOfStudy : course.getYearOfStudy(),
            course.lastSemester(),
            course.getModules().stream()
                .map(module -> new CurriculumView.Module(module.name(), module.cfu(), course.teachingSemester(module.id())))
                .toList());
    }
}
