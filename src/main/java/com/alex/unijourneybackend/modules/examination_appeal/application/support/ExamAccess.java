package com.alex.unijourneybackend.modules.examination_appeal.application.support;

import java.time.LocalDate;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.examination_appeal.domain.service.LectureCalendar;
import com.alex.unijourneybackend.modules.regulation.application.api.RegulationDirectory;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

/** From when a student can sit the exam of a course: the one rule behind booking, lists and notifications. */
@Component
public class ExamAccess {

    private final RegulationDirectory regulations;

    public ExamAccess(RegulationDirectory regulations) {
        this.regulations = regulations;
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
        // the calendar belongs to the year of the lectures: it is the same for everybody who follows them
        Regulation regulation = regulations.inForceIn(LectureCalendar.yearTaught(yearsCountedFrom, year));
        return new LectureCalendar(regulation.firstSemesterEnd(), regulation.secondSemesterEnd())
            .examsOpenOn(yearsCountedFrom, year, course.teachingSemester(moduleId));
    }
}
