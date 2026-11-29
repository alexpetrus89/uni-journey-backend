package com.alex.unijourneybackend.modules.study_plan.application.service;

import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.student.application.assembler.StudyPlanResponseAssembler;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.study_plan.application.query.GetAvailableCoursesQuery;
import com.alex.unijourneybackend.modules.study_plan.application.query.GetStudyPlanQuery;
import com.alex.unijourneybackend.modules.study_plan.web.dto.response.StudyPlanResponse;


@Service
public class StudyPlanQueryService {

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final StudentRepositoryPort studentPort;
    private final StudyPlanResponseAssembler assembler;

    public StudyPlanQueryService(
        CourseRepositoryPort coursePort,
        DegreeCourseRepositoryPort degreeCoursePort,
        StudentRepositoryPort studentPort,
        StudyPlanResponseAssembler assembler
    ) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
        this.studentPort = studentPort;
        this.assembler = assembler;
    }

    @Transactional(readOnly = true)
    public StudyPlanResponse getStudyPlan(GetStudyPlanQuery query) {
        return assembler.assemble(findStudent(query.username()).getStudyPlan());
    }

    @SuppressWarnings("null")
    @Transactional(readOnly = true)
    public List<StudyPlanResponse.CourseDto> getAvailableCourses(GetAvailableCoursesQuery query) {
        Student student = findStudent(query.username());

        DegreeCourse degreeCourse = degreeCoursePort
            .findByName(query.degreeCourseName())
            .orElseThrow(() -> new NoSuchElementException("Degree course not found: " + query.degreeCourseName()));

        return coursePort
            .findByDegreeCourseId(PageQuery.unpaged(), degreeCourse.getId())
            .content()
            .stream()
            .filter(c -> !student.hasCourseInStudyPlan(c.getId()))
            .filter(c -> !c.isMandatoryCourse())
            .filter(c -> !c.isMandatoryCourse())
            .sorted(Comparator.comparing(Course::getYearOfStudy).thenComparing(Course::getName))
            .map(c -> assembler.toCourseDto(c, degreeCourse.getName()))
            .toList();
    }

    private Student findStudent(String username) {
        return studentPort
            .findByUsername(Objects.requireNonNull(username, "Username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student not found: " + username));
    }


}
