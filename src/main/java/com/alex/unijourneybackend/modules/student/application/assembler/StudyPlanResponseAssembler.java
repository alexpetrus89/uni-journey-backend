package com.alex.unijourneybackend.modules.student.application.assembler;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.study_plan.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.study_plan.web.dto.response.StudyPlanResponse;

@Component
public class StudyPlanResponseAssembler {

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;

    public StudyPlanResponseAssembler(CourseRepositoryPort coursePort, DegreeCourseRepositoryPort degreeCoursePort) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
    }

    public StudyPlanResponse assemble(StudyPlan plan) {
        Map<DegreeCourseId, String> degreeNames = new HashMap<>();

        List<StudyPlanResponse.CourseDto> courses = plan
            .getCourseIds()
            .stream()
            .<Course>flatMap(id -> coursePort.findById(Objects.requireNonNull(id, "Course ID cannot be null")).stream())
            .sorted(Comparator.comparing((Course course) -> Objects.requireNonNull(course.getYearOfStudy()))
                .thenComparing(course -> Objects.requireNonNull(course.getName())))
            .<StudyPlanResponse.CourseDto>map(course -> toCourseDto(course,degreeNames.computeIfAbsent(course.getDegreeCourseId(), this::degreeCourseName)))
            .toList();

        return new StudyPlanResponse(plan.getOrdering(), courses);
    }

    public StudyPlanResponse.CourseDto toCourseDto(Course course, String degreeCourseName) {
        return new StudyPlanResponse.CourseDto(
            course.getName(),
            degreeCourseName,
            course.getCfu(),
            course.getYearOfStudy(),
            course.isMandatoryCourse(),
            course.getType().name()
        );
    }

    private String degreeCourseName(DegreeCourseId id) {
        return degreeCoursePort
            .findById(Objects.requireNonNull(id))
            .map(degreeCourse -> Objects.requireNonNull(degreeCourse.getName()))
            .orElse(null);
    }


}