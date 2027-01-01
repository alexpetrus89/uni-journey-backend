package com.alex.unijourneybackend.modules.examination.domain.model;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.examination.domain.valueobject.ExaminationId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/**
 * A module of an integrated course passed by a student (grade accepted). It is not a booklet entry:
 * the course is recorded in the booklet once every module is passed while the others still count
 * ({@link IntegratedExamProgress}); then the result points to that entry. How long it counts is decided when it is
 * accepted, by the regulation of the student: by default only in the academic year of the exam. A result still pending
 * after that has lapsed: the module must be taken again.
 */
public final class ModuleResult {

    private final UUID id;
    private final Register register;
    private final CourseId courseId;
    private final CourseModuleId moduleId;
    private final String moduleNameSnapshot;
    private final int cfu;
    private final int grade;
    private final boolean withHonors;
    private final LocalDate date;
    private final AcademicYear academicYear;
    private final AcademicYear validThrough;
    private ExaminationId examinationId;   // the booklet entry of the whole course, null while pending

    private ModuleResult(
        UUID id, Register register, CourseId courseId, CourseModuleId moduleId, String moduleNameSnapshot,
        int cfu, int grade, boolean withHonors, LocalDate date, AcademicYear academicYear, AcademicYear validThrough, ExaminationId examinationId
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.register = Objects.requireNonNull(register, "register must not be null");
        this.courseId = Objects.requireNonNull(courseId, "courseId must not be null");
        this.moduleId = Objects.requireNonNull(moduleId, "moduleId must not be null");
        this.moduleNameSnapshot = Objects.requireNonNull(moduleNameSnapshot, "module name must not be null");
        this.cfu = cfu;
        this.grade = grade;
        this.withHonors = withHonors;
        this.date = Objects.requireNonNull(date, "date must not be null");
        this.academicYear = Objects.requireNonNull(academicYear, "academicYear must not be null");
        this.validThrough = Objects.requireNonNull(validThrough, "validThrough must not be null");
        Guard.isTrue(!validThrough.isBefore(academicYear), "A module counts at least in the year in which it is passed");
        this.examinationId = examinationId;
    }

    /** A module passed on {@code date}: it counts in the academic year of that date. */
    public static ModuleResult of(Course course, CourseModuleId moduleId, Register register, int grade, boolean withHonors, LocalDate date) {
        return of(course, moduleId, register, grade, withHonors, date, AcademicYear.of(date));
    }

    /** @param validThrough the last academic year in which it counts */
    public static ModuleResult of(
        Course course, CourseModuleId moduleId, Register register, int grade, boolean withHonors, LocalDate date, AcademicYear validThrough
    ) {
        Objects.requireNonNull(course, "course must not be null");
        CourseModule module = course.requireModule(Objects.requireNonNull(moduleId, "moduleId must not be null"));
        Guard.isTrue(grade >= Examination.MIN_GRADE && grade <= Examination.MAX_GRADE, "Grade must be between 18 and 30");
        Guard.isTrue(!withHonors || grade == Examination.MAX_GRADE, "Honors can only be awarded with the maximum grade");
        return new ModuleResult(UUID.randomUUID(), register, course.getId(), module.id(), module.name(), module.cfu(),
            grade, withHonors, date, AcademicYear.of(date), validThrough, null);
    }

    public static ModuleResult restore(
        UUID id, Register register, CourseId courseId, CourseModuleId moduleId, String moduleNameSnapshot,
        int cfu, int grade, boolean withHonors, LocalDate date, AcademicYear academicYear, AcademicYear validThrough, ExaminationId examinationId
    ) {
        return new ModuleResult(id, register, courseId, moduleId, moduleNameSnapshot, cfu, grade, withHonors, date, academicYear, validThrough, examinationId);
    }

    // ----- rules
    /** Already part of a booklet entry. */
    public boolean isRecorded() { return examinationId != null; }

    /** Part of that booklet entry. */
    public boolean isRecordedIn(Examination examination) {
        return examinationId != null && examinationId.equals(examination.getId());
    }

    /** Counts towards the course in that academic year. */
    public boolean isValidIn(AcademicYear year) { return !isRecorded() && !year.isBefore(academicYear) && !validThrough.isBefore(year); }

    /** Pending past the last year in which it counts. */
    public boolean hasLapsed(LocalDate today) { return !isRecorded() && validThrough.isBefore(AcademicYear.of(today)); }

    /** Last day on which the other modules can be passed for this result to count. */
    public LocalDate validUntil() { return validThrough.lastDay(); }

    void recordIn(ExaminationId examination) {
        if (isRecorded()) throw new StateConflictException("This module result is already recorded in the booklet.");
        this.examinationId = Objects.requireNonNull(examination, "examination must not be null");
    }

    public UUID getId() { return id; }
    public Register getRegister() { return register; }
    public CourseId getCourseId() { return courseId; }
    public CourseModuleId getModuleId() { return moduleId; }
    public String getModuleNameSnapshot() { return moduleNameSnapshot; }
    public int getCfu() { return cfu; }
    public int getGrade() { return grade; }
    public boolean isWithHonors() { return withHonors; }
    public LocalDate getDate() { return date; }
    public AcademicYear getAcademicYear() { return academicYear; }
    public AcademicYear getValidThrough() { return validThrough; }
    public ExaminationId getExaminationId() { return examinationId; }

    @Override public boolean equals(Object o) { return this == o || (o instanceof ModuleResult r && id.equals(r.id)); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() {
        return "ModuleResult{register=" + register + ", moduleId=" + moduleId + ", grade=" + grade + ", year=" + academicYear
            + ", examinationId=" + examinationId + '}';
    }
}
