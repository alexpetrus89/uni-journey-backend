package com.alex.unijourneybackend.modules.student.application.readmodel;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.student.application.port.out.PassedCoursesPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.CareerEnrollmentPolicy;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Graduation;

/** Builds the career read models; the actions come from the career rules of the domain. */
@Component
public class CareerViewAssembler {

    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final CourseRepositoryPort coursePort;
    private final PassedCoursesPort passedCourses;

    public CareerViewAssembler(DegreeCourseRepositoryPort degreeCoursePort, CourseRepositoryPort coursePort, PassedCoursesPort passedCourses) {
        this.degreeCoursePort = degreeCoursePort;
        this.coursePort = coursePort;
        this.passedCourses = passedCourses;
    }

    /** All the careers of a student (newest first) and whether a master can be started. */
    public CareersView all(List<Student> careers, Student current) {
        Map<Student, DegreeType> types = degreeTypes(careers);
        List<CareerView> views = careers.stream().map(career -> view(career, current)).toList();
        Set<CareerAction> actions = !careers.isEmpty() && CareerEnrollmentPolicy.canEnrollInMaster(types)
            ? EnumSet.of(CareerAction.ENROLL)
            : EnumSet.noneOf(CareerAction.class);
        return new CareersView(views, actions);
    }

    /** A career with its progress (CFU registered in the booklet out of the CFU of the plan). */
    public CareerView view(Student career, Student current) {
        Set<CourseId> passed = passedCourses.passedCourseIds(career.getRegister());
        List<Course> planCourses = career.getStudyPlan().getCourseIds().stream()
            .flatMap(id -> coursePort.findById(Objects.requireNonNull(id)).stream())
            .toList();
        int totalCfu = planCourses.stream().mapToInt(c -> Objects.requireNonNull(c.getCfu())).sum();
        int earnedCfu = planCourses.stream().filter(c -> passed.contains(c.getId())).mapToInt(c -> Objects.requireNonNull(c.getCfu())).sum();
        return build(career, current, earnedCfu, totalCfu);
    }

    /** The current career of a student without its progress (lists: no course lookups). */
    public CareerView summary(Student current) {
        return build(current, current, null, null);
    }

    private CareerView build(Student career, Student current, Integer earnedCfu, Integer totalCfu) {
        DegreeCourse degreeCourse = degreeCoursePort.findById(Objects.requireNonNull(career.getDegreeCourseId())).orElse(null);
        return new CareerView(
            career.getCareerId().toString(),
            career.getRegister().value(),
            degreeCourse == null ? null : new StudentView.DegreeCourse(
                String.valueOf(degreeCourse.getId()), degreeCourse.getName(), degreeCourse.getGraduationClass().name(), degreeCourse.getDuration()),
            career.getStatus().name(),
            current != null && career.equals(current),
            career.getEnrolledOn(),
            career.getGraduation().map(g -> g.date()).orElse(null),
            career.getGraduation().map(g -> g.finalGrade()).orElse(null),
            career.getGraduation().map(g -> g.honors()).orElse(false),
            earnedCfu,
            totalCfu);
    }

    /** The administrator's actions on the current career of a student. */
    public Set<CareerAction> adminActions(Student current) {
        return current.canGraduate(passedCourses.passedCourseIds(current.getRegister()))
            ? EnumSet.of(CareerAction.GRADUATE)
            : EnumSet.noneOf(CareerAction.class);
    }

    /** The type (bachelor, master) of the degree course of each career. */
    public Map<Student, DegreeType> degreeTypes(List<Student> careers) {
        Map<Student, DegreeType> types = new LinkedHashMap<>();
        for (Student career : careers)
            // a degree course that no longer exists has no type (null): it counts as no bachelor
            types.put(career, degreeCoursePort.findById(Objects.requireNonNull(career.getDegreeCourseId()))
                .map(degreeCourse -> degreeCourse.getGraduationClass()).orElse(null));
        return types;
    }
}
