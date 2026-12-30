package com.alex.unijourneybackend.modules.curriculum.domain.model;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

/**
 * A study plan already filled in: the courses every student who chooses it gets, and the slots left to the
 * student. A template: enrolling copies it, so who is enrolled does not depend on it any more.
 */
public record Curriculum(
    DegreeCourseId degreeCourseId,
    String name,
    String description,
    List<PlannedCourse> courses,
    List<ElectiveSlot> slots
) {

    /** @param yearOfStudy the year in this curriculum, null when it is the year of the course */
    public record PlannedCourse(CourseId courseId, Integer yearOfStudy) {
        public PlannedCourse {
            Objects.requireNonNull(courseId, "courseId must not be null");
            Guard.isTrue(yearOfStudy == null || yearOfStudy > 0, "yearOfStudy must be positive");
        }
    }

    /** @param options the courses it is limited to; none: a free choice */
    public record ElectiveSlot(int yearOfStudy, int semester, int cfu, Set<CourseId> options) {
        public ElectiveSlot {
            Guard.isTrue(yearOfStudy > 0, "yearOfStudy must be positive");
            Guard.isTrue(semester == 1 || semester == 2, "semester must be 1 or 2");
            Guard.isTrue(cfu > 0, "cfu must be positive");
            options = Set.copyOf(options);
        }
    }

    public Curriculum {
        Objects.requireNonNull(degreeCourseId, "degreeCourseId must not be null");
        Guard.hasText(name, "curriculum name must not be blank");
        courses = List.copyOf(courses);
        slots = List.copyOf(slots);
        Set<CourseId> fixed = new HashSet<>();
        for (PlannedCourse course : courses)
            Guard.isTrue(fixed.add(course.courseId()), "A curriculum cannot hold the same course twice");
        for (ElectiveSlot slot : slots)
            Guard.isTrue(slot.options().stream().noneMatch(fixed::contains), "A course of the curriculum cannot be an elective of it");
    }
}
