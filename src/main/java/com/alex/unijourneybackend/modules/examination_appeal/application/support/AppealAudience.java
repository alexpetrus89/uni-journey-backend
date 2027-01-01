package com.alex.unijourneybackend.modules.examination_appeal.application.support;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.port.out.ModuleResultRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.student.application.api.ConditionalEnrollments;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort.PlannedCourse;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The students an appeal is for: those who could book it now. Same rules as the booking (active
 * career, course in the study plan and open to the student, prerequisites passed, not passed yet, enrollment not conditional), asked for all the students at once.
 */
@Component
public class AppealAudience {

    private final ExaminationAppealRepositoryPort appeals;
    private final StudentRepositoryPort students;
    private final ExaminationRepositoryPort examinations;
    private final ModuleResultRepositoryPort moduleResults;
    private final CourseRepositoryPort courses;
    private final ExamAccess access;
    private final MissingPrerequisites prerequisites;
    private final ConditionalEnrollments conditional;
    private final Clock clock;

    public AppealAudience(
        ExaminationAppealRepositoryPort appeals,
        StudentRepositoryPort students,
        ExaminationRepositoryPort examinations,
        ModuleResultRepositoryPort moduleResults,
        CourseRepositoryPort courses,
        ExamAccess access,
        MissingPrerequisites prerequisites,
        ConditionalEnrollments conditional,
        Clock clock
    ) {
        this.courses = courses;
        this.access = access;
        this.prerequisites = prerequisites;
        this.conditional = conditional;
        this.appeals = appeals;
        this.students = students;
        this.examinations = examinations;
        this.moduleResults = moduleResults;
        this.clock = clock;
    }

    /** The accounts of those students; nobody when the appeal was deleted meanwhile or is closed. */
    @Transactional(readOnly = true)
    public List<UserId> whoCanBook(Long appealId) {
        return appeals.findById(appealId)
            .filter(appeal -> appeal.isBookable(LocalDate.now(clock)))
            .map(this::whoCanBook)
            .orElseGet(List::of);
    }

    private List<UserId> whoCanBook(ExaminationAppeal appeal) {
        Course course = courses.findById(appeal.getCourseId())
            .orElseThrow(() -> new IllegalStateException("Course not found: " + appeal.getCourseId()));
        Set<Register> passed = examinations.findRegistersByCourseId(appeal.getCourseId());
        Set<Register> modulePassed = appeal.isForModule() ? passedModule(appeal) : Set.of();
        Set<Register> waiting = prerequisites.studentsWaitingFor(appeal.getCourseId());
        Set<UserId> unverified = conditional.all();
        return students.findActiveByStudyPlanCourse(appeal.getCourseId()).stream()
            .filter(student -> !appeal.getDate().isBefore(
                access.opensOn(student.yearsCountedFrom(), student.placement(), course, appeal.getModuleId())))
            .filter(student -> !unverified.contains(student.accountId()))
            .filter(student -> !waiting.contains(student.register()))
            .filter(student -> !passed.contains(student.register()))
            .filter(student -> !modulePassed.contains(student.register()))
            .filter(student -> !appeal.isBookedBy(student.register()))
            .map(PlannedCourse::accountId)
            .toList();
    }

    /** A module passed in the academic year of the appeal counts until 31 August: no retake. */
    private Set<Register> passedModule(ExaminationAppeal appeal) {
        AcademicYear year = AcademicYear.of(appeal.getDate());
        return moduleResults.findByCourseId(appeal.getCourseId()).stream()
            .filter(result -> result.getModuleId().equals(appeal.getModuleId()) && result.isValidIn(year))
            .map(result -> result.getRegister())
            .collect(Collectors.toSet());
    }
}
