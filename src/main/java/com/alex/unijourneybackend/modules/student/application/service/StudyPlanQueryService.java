package com.alex.unijourneybackend.modules.student.application.service;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.student.application.port.out.PassedCoursesPort;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.application.query.getavailablecourses.GetAvailableCoursesQuery;
import com.alex.unijourneybackend.modules.student.application.query.getstudyplan.GetStudyPlanQuery;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanCourseView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanViewAssembler;

@Service
public class StudyPlanQueryService {

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final StudentRepositoryPort studentPort;
    private final StudyPlanViewAssembler assembler;
    private final PassedCoursesPort passedCourses;

    public StudyPlanQueryService(
        CourseRepositoryPort coursePort,
        DegreeCourseRepositoryPort degreeCoursePort,
        StudentRepositoryPort studentPort,
        StudyPlanViewAssembler assembler,
        PassedCoursesPort passedCourses
    ) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
        this.studentPort = studentPort;
        this.assembler = assembler;
        this.passedCourses = passedCourses;
    }

    @Transactional(readOnly = true)
    public StudyPlanView getStudyPlan(GetStudyPlanQuery query) {
        Student student = findStudent(query.username());
        // a closed career's plan is history: nothing can be replaced any more
        return student.isActive()
            ? assembler.forStudent(student.getStudyPlan(), passedCourses.passedCourseIds(student.getRegister()))
            : assembler.plain(student.getStudyPlan());
    }

    /** Non-mandatory courses not yet in the plan; SWAP_IN only for those with the CFU of the replaced course. */
    @Transactional(readOnly = true)
    public List<StudyPlanCourseView> getAvailableCourses(GetAvailableCoursesQuery query) {
        Student student = findStudent(query.username());
        DegreeCourse degreeCourse = findDegreeCourse(query.degreeCourseName());
        List<Course> candidates = coursePort
            .findByDegreeCourseId(PageQuery.unpaged(), Objects.requireNonNull(degreeCourse.getId()))
            .content()
            .stream()
            .filter(c -> !student.hasCourseInStudyPlan(c.getId()))
            .filter(c -> !c.isMandatoryCourse())
            .toList();
        // a closed career swaps nothing: candidates are only browsed
        Integer replacedCfu = !student.isActive() ? null : replacedCourse(student, query.replacing(), query.replacingDegreeCourse())
            .filter(c -> !c.isMandatoryCourse())
            .map(c -> c.getCfu()) // NOSONAR java:S1612
            .orElse(null);
        return assembler.candidates(candidates, degreeCourse.getName(), replacedCfu);
    }

    private Optional<Course> replacedCourse(Student student, String name, String degreeCourseName) {
        if (name == null || name.isBlank()) return Optional.empty();
        return student.getStudyPlan().getCourseIds().stream()
            .flatMap(id -> coursePort.findById(Objects.requireNonNull(id)).stream())
            .filter(c -> c.getName().equals(name))
            .filter(c -> degreeCourseName == null || degreeCoursePort
                .findById(Objects.requireNonNull(c.getDegreeCourseId()))
                .map(dc -> degreeCourseName.equals(dc.getName()))
                .orElse(false))
            .findFirst();
    }

    private DegreeCourse findDegreeCourse(String name) {
        return degreeCoursePort
            .findByName(Objects.requireNonNull(name, "Degree course name must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Degree course not found: " + name));
    }

    private Student findStudent(String username) {
        return studentPort
            .findByUsername(Objects.requireNonNull(username, "Username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student not found: " + username));
    }
}
