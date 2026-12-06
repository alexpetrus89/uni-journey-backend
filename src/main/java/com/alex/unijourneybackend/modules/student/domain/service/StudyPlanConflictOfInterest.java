package com.alex.unijourneybackend.modules.student.domain.service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

/**
 * Conflict of interest of a person who is both professor and student: the study plan cannot
 * contain a course they teach ({@code course.professorCode == own professorCode}).
 */
public final class StudyPlanConflictOfInterest {

    private StudyPlanConflictOfInterest() {}

    /**
     * Initial plan of a new student profile.
     *
     * @param ownProfessorCode the professor code of the same account, empty if it has no professor profile
     * @param planCourses the courses of the plan
     */
    public static void checkPlan(Optional<ProfessorCode> ownProfessorCode, Collection<Course> planCourses) {
        if (ownProfessorCode.isEmpty()) return;
        List<String> taught = planCourses.stream()
            .filter(course -> ownProfessorCode.get().equals(course.getProfessorCode()))
            .map(course -> Objects.requireNonNull(course).getName())
            .sorted()
            .toList();
        if (!taught.isEmpty())
            throw new ConflictOfInterestException(
                "You teach " + String.join(", ", taught) + ": a course you teach cannot be in your study plan.");
    }

    /** Course added to the plan (swap). */
    public static void checkCourseToAdd(Optional<ProfessorCode> ownProfessorCode, Course course) {
        Objects.requireNonNull(course, "course must not be null");
        checkPlan(ownProfessorCode, List.of(course));
    }
}
