package com.alex.unijourneybackend.modules.examination.application.assembler;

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
import com.alex.unijourneybackend.modules.examination.web.dto.response.ExaminationResponse;

@Component
public class ExaminationResponseAssembler {

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;

    public ExaminationResponseAssembler(CourseRepositoryPort coursePort, DegreeCourseRepositoryPort degreeCoursePort) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
    }

    public ExaminationResponse assemble(Examination examination) {
        CourseId courseId = examination.getCourseId();
        return assemble(examination, courseId == null ? null : coursePort.findById(courseId).orElse(null));
    }

    public ExaminationResponse assemble(Examination examination, Course course) {
        return build(examination, course, new HashMap<>());
    }

    public List<ExaminationResponse> assembleAll(Collection<Examination> examinations) {
        Map<CourseId, Optional<Course>> courses = new HashMap<>();
        Map<DegreeCourseId, String> degreeNames = new HashMap<>();
        return examinations.stream()
            .map(x -> build(x, courses.computeIfAbsent(x.getCourseId(), coursePort::findById).orElse(null), degreeNames))
            .toList();
    }

    private ExaminationResponse build(Examination x, Course course, Map<DegreeCourseId, String> degreeNames) {
        String degreeName = course == null ? null
            : degreeNames.computeIfAbsent(course.getDegreeCourseId(),
                id -> degreeCoursePort
                    .findById(Objects.requireNonNull(id, "Id cannot be null"))
                    .map(degreeCourse -> Objects.requireNonNull(degreeCourse, "Degree course cannot be null").getName())
                    .orElse(null));
        return new ExaminationResponse(
            x.getCourseNameSnapshot(),  // nome storico, non quello attuale del corso
            course == null ? null : course.getCfu(),
            x.getGrade(),
            x.isWithHonors(),
            x.getDate(),
            degreeName
        );
    }


}