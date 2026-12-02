package com.alex.unijourneybackend.modules.examination.application.readmodel;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;

@Component
public class BookletEntryViewAssembler {

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;

    public BookletEntryViewAssembler(CourseRepositoryPort coursePort, DegreeCourseRepositoryPort degreeCoursePort) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
    }

    public BookletEntryView assemble(Examination examination) {
        CourseId courseId = examination.getCourseId();
        return assemble(examination, courseId == null ? null : coursePort.findById(courseId).orElse(null));
    }

    public BookletEntryView assemble(Examination examination, Course course) {
        return build(examination, course, new HashMap<>());
    }

    public List<BookletEntryView> assembleAll(Collection<Examination> examinations) {
        Map<CourseId, Optional<Course>> courses = new HashMap<>();
        Map<DegreeCourseId, String> degreeNames = new HashMap<>();
        return examinations
            .stream()
            .map(x -> build(x, courses.computeIfAbsent(x.getCourseId(), coursePort::findById).orElse(null), degreeNames))
            .toList();
    }

    private BookletEntryView build(Examination x, Course course, Map<DegreeCourseId, String> degreeNames) {
        String degreeName = course == null ? null
            : degreeNames.computeIfAbsent(course.getDegreeCourseId(),
                id -> degreeCoursePort
                    .findById(Objects.requireNonNull(id, "Id cannot be null"))
                    .map(degreeCourse -> Objects.requireNonNull(degreeCourse, "Degree course cannot be null").getName())
                    .orElse(null));
        return new BookletEntryView(
            x.getCourseNameSnapshot(),  // nome storico, non quello attuale del corso
            course == null ? null : course.getCfu(),
            x.getGrade(),
            x.isWithHonors(),
            x.getDate(),
            degreeName
        );
    }


}