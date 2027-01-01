package com.alex.unijourneybackend.modules.examination.domain.model;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/**
 * Where a student stands with an integrated course: which modules are passed in an academic year.
 * The rule: the course is recorded once every module is passed <em>and still counts in the same academic year</em>.
 * How many years a module counts is in {@link ModuleResult}: by default one, so it lapses when its academic year ends.
 */
public final class IntegratedExamProgress {

    private final Course course;
    private final List<ModuleResult> results;

    private IntegratedExamProgress(Course course, List<ModuleResult> results) {
        this.course = course;
        this.results = results;
    }

    /** @param results the student's results for this course (any year, recorded or not) */
    public static IntegratedExamProgress of(Course course, Collection<ModuleResult> results) {
        Objects.requireNonNull(course, "course must not be null");
        Guard.isTrue(course.isIntegrated(), "Only an integrated course is passed module by module");
        Objects.requireNonNull(results, "results must not be null");
        Guard.isTrue(results.stream().allMatch(r -> r.getCourseId().equals(course.getId())), "results of another course");
        return new IntegratedExamProgress(course, List.copyOf(results));
    }

    /** The module's result that still counts in that academic year, if any. */
    public Optional<ModuleResult> validResult(CourseModuleId moduleId, AcademicYear year) {
        return results.stream().filter(r -> r.getModuleId().equals(moduleId) && r.isValidIn(year)).findFirst();
    }

    /** Passed and still valid in that year: the module cannot be taken again. */
    public boolean isModulePassed(CourseModuleId moduleId, AcademicYear year) {
        return validResult(moduleId, year).isPresent();
    }

    /** The modules still to pass in that year. */
    public List<CourseModule> missingIn(AcademicYear year) {
        return course.getModules().stream().filter(module -> !isModulePassed(module.id(), year)).toList();
    }

    public boolean isCompleteIn(AcademicYear year) { return missingIn(year).isEmpty(); }

    /**
     * Records the course in the booklet with the module results of that year: grade = CFU-weighted
     * mean of the module grades rounded half up, honours only when every module has them, date of
     * the last module. The results then point to the new entry.
     */
    public Examination record(Register register, String studentFirstName, String studentLastName, AcademicYear year) {
        if (!isCompleteIn(year))
            throw new StateConflictException("Every module of '%s' must be passed in the academic year %s.".formatted(course.getName(), year));
        Map<CourseModuleId, ModuleResult> valid = new LinkedHashMap<>();
        course.getModules().forEach(module -> valid.put(module.id(), validResult(module.id(), year).orElseThrow()));
        Guard.isTrue(valid.values().stream().allMatch(r -> r.getRegister().equals(register)), "results of another student");

        Examination examination = Examination.ofModules(course, register, studentFirstName, studentLastName, valid.values());
        valid.values().forEach(result -> result.recordIn(examination.getId()));
        return examination;
    }

    public List<ModuleResult> results() { return results; }
}
