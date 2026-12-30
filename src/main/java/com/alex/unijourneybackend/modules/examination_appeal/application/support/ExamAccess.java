package com.alex.unijourneybackend.modules.examination_appeal.application.support;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.examination_appeal.domain.service.LectureCalendar;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

/** From when a student can sit the exam of a course: the one rule behind booking, lists and notifications. */
@Component
public class ExamAccess {

    private final LectureCalendar calendar;

    /** The days are written {@code MM-dd}. */
    public ExamAccess(
        @Value("${app.exams.first-semester-lectures-end}") String firstSemesterEnd,
        @Value("${app.exams.second-semester-lectures-end}") String secondSemesterEnd
    ) {
        this.calendar = new LectureCalendar(MonthDay.parse("--" + firstSemesterEnd), MonthDay.parse("--" + secondSemesterEnd));
    }

    /** @param moduleId the module examined, null for a course examined as a whole */
    public LocalDate opensOn(Student student, Course course, CourseModuleId moduleId) {
        return opensOn(student.getYearsCountedFrom(), student.getStudyPlan().placementOf(course.getId()).orElse(null), course, moduleId);
    }

    /**
     * @param yearsCountedFrom see {@link Student#getYearsCountedFrom()}
     * @param placement year of the course in the plan when it took another course's slot, else null
     */
    public LocalDate opensOn(LocalDate yearsCountedFrom, Integer placement, Course course, CourseModuleId moduleId) {
        Objects.requireNonNull(yearsCountedFrom, "yearsCountedFrom must not be null");
        int year = placement != null ? placement : course.getYearOfStudy();
        return calendar.examsOpenOn(yearsCountedFrom, year, course.teachingSemester(moduleId));
    }
}
