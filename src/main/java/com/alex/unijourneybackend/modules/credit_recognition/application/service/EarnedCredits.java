package com.alex.unijourneybackend.modules.credit_recognition.application.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PlanCourse;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.student.application.api.ElectivePlaces;
import com.alex.unijourneybackend.modules.student.application.port.out.PassedCoursesPort;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** What a student brings from the other masters and what the new study plan still asks for. */
@Component
class EarnedCredits {

    private final StudentRepositoryPort students;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final CourseRepositoryPort courses;
    private final PassedCoursesPort passed;
    private final ElectivePlaces electives;
    private final ExamRecognitionService recognition;

    EarnedCredits(
        StudentRepositoryPort students, DegreeCourseRepositoryPort degreeCourses, CourseRepositoryPort courses, PassedCoursesPort passed,
        ElectivePlaces electives, ExamRecognitionService recognition
    ) {
        this.students = students;
        this.degreeCourses = degreeCourses;
        this.courses = courses;
        this.passed = passed;
        this.electives = electives;
        this.recognition = recognition;
    }

    /** The courses of the plan, the electives that could enter it, and which are which. */
    record Plan(List<PlanCourse> courses, Map<CourseId, Course> electives) {}

    /** The master is another one after a master already awarded. */
    boolean isSecondMaster(Student career) {
        return isMaster(career) && otherMasters(career).stream().anyMatch(other -> other.getStatus() == CareerStatus.GRADUATED);
    }

    /**
     * The exams taken in the other masters of the same person. Those of a bachelor's do not count at a higher level: they were needed to
     * enter it.
     */
    List<PassedExam> examsBefore(UserId account, Register register) {
        return students.findCareers(account).stream()
            .filter(career -> !career.getRegister().equals(register) && isMaster(career))
            .flatMap(career -> recognition.examsTaken(career.getRegister()).stream())
            .toList();
    }

    Plan planOf(Student career) {
        Set<CourseId> done = passed.passedCourseIds(career.getRegister());
        List<PlanCourse> planned = new ArrayList<>(courses.findAllByIds(career.getStudyPlan().getCourseIds()).values().stream()
            .filter(course -> course.getActivity() == CourseActivity.TAUGHT && !done.contains(course.getId()))
            .map(course -> planned(course, career.getStudyPlan().placementOf(course.getId()).orElse(course.getYearOfStudy())))
            .sorted(Comparator.comparing(PlanCourse::yearOfStudy).thenComparing(PlanCourse::name))
            .toList());
        Map<CourseId, Course> choices = new HashMap<>();
        electives.options(career).stream()
            .filter(option -> option.course().getActivity() == CourseActivity.TAUGHT)
            .sorted(Comparator.comparing((ElectivePlaces.Option option) -> option.yearOfStudy()).thenComparing(option -> option.course().getName()))
            .forEach(option -> {
                choices.put(option.course().getId(), option.course());
                planned.add(planned(option.course(), option.yearOfStudy()));
            });
        return new Plan(List.copyOf(planned), Map.copyOf(choices));
    }

    private List<Student> otherMasters(Student career) {
        return students.findCareers(career.getId()).stream().filter(other -> !other.equals(career) && isMaster(other)).toList();
    }

    private boolean isMaster(Student career) {
        return degreeCourses.findById(career.getDegreeCourseId()).filter(course -> course.getGraduationClass() == DegreeType.MASTER).isPresent();
    }

    private static PlanCourse planned(Course course, int year) {
        return new PlanCourse(course.getId(), course.getName(), course.getType(), course.getCfu(), year);
    }
}
