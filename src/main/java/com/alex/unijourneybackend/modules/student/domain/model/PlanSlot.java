package com.alex.unijourneybackend.modules.student.domain.model;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;

/**
 * A place of the study plan left to the student by its curriculum. Part of the {@link StudyPlan} aggregate, which
 * keeps the chosen course among those of the plan.
 *
 * @param options the courses it is limited to; none: a free choice
 * @param chosen  the course that fills it, null while it is empty
 */
public record PlanSlot(UUID id, int yearOfStudy, int semester, int cfu, Set<CourseId> options, CourseId chosen) {

    public PlanSlot {
        Objects.requireNonNull(id, "slot id must not be null");
        Guard.isTrue(yearOfStudy > 0, "yearOfStudy must be positive");
        Guard.isTrue(semester == 1 || semester == 2, "semester must be 1 or 2");
        Guard.isTrue(cfu > 0, "cfu must be positive");
        options = Set.copyOf(options);
    }

    public static PlanSlot empty(int yearOfStudy, int semester, int cfu, Set<CourseId> options) {
        return new PlanSlot(UUID.randomUUID(), yearOfStudy, semester, cfu, options, null);
    }

    public boolean isEmpty() { return chosen == null; }
    public boolean isFree() { return options.isEmpty(); }
    public Optional<CourseId> chosenCourse() { return Optional.ofNullable(chosen); }

    /** The slot takes a course with these CFU, as far as the slot alone can say. */
    public boolean accepts(CourseId course, int courseCfu) {
        return courseCfu == cfu && (isFree() || options.contains(course));
    }

    PlanSlot filledWith(CourseId course) {
        return new PlanSlot(id, yearOfStudy, semester, cfu, options, course);
    }
}
