package com.alex.unijourneybackend.modules.study_plan.domain.model;

import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import com.alex.unijourneybackend.common.validation.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.study_plan.domain.valueobject.StudyPlanId;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;

public final class StudyPlan {

    public static final int ORDERING_MAX_LENGTH = 255;
    private static final String COURSE_ID_NOT_NULL = "courseId must not be null";

    private final StudyPlanId id;
    private String ordering;
    private final Set<CourseId> courseIds;

    // Creazione
    public StudyPlan(String ordering, Set<CourseId> courseIds) {
        this.id = StudyPlanId.newId();
        this.ordering = validateOrdering(ordering);
        this.courseIds = new HashSet<>(Objects.requireNonNull(courseIds, "courseIds must not be null"));
    }

    private StudyPlan(StudyPlanId id, String ordering, Set<CourseId> courseIds) {
        this.id = id;
        this.ordering = ordering;
        this.courseIds = new HashSet<>(courseIds);
    }

    // Ricostruzione dalla persistenza
    public static StudyPlan restore(StudyPlanId id, String ordering, Set<CourseId> courseIds) {
        return new StudyPlan(id, ordering, courseIds);
    }

    public StudyPlanId getId() { return id; }
    public String getOrdering() { return ordering; }
    public Set<CourseId> getCourseIds() { return Collections.unmodifiableSet(courseIds); }

    public void changeOrdering(String ordering) { this.ordering = validateOrdering(ordering); }

    public void addCourse(CourseId courseId) {
        Objects.requireNonNull(courseId, COURSE_ID_NOT_NULL);
        if (!courseIds.add(courseId))
            throw new DomainValidationException("Course already present in study plan: " + courseId);
    }

    public void removeCourse(CourseId courseId) {
        Objects.requireNonNull(courseId, COURSE_ID_NOT_NULL);
        if (!courseIds.remove(courseId))
            throw new DomainValidationException("Course not found in study plan: " + courseId);
    }

    public boolean containsCourse(CourseId courseId) {
        Objects.requireNonNull(courseId, COURSE_ID_NOT_NULL);
        return courseIds.contains(courseId);
    }

    private static String validateOrdering(String ordering) {
        Guard.hasText(ordering, "ordering must not be blank");
        String trimmed = ordering.trim();
        Guard.isTrue(trimmed.length() <= ORDERING_MAX_LENGTH,
            "ordering must be at most " + ORDERING_MAX_LENGTH + " characters");
        return trimmed;
    }

    @Override public boolean equals(Object o) { return this == o || (o instanceof StudyPlan other && id.equals(other.id)); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() { return "StudyPlan{id=" + id + ", ordering='" + ordering + "', courseIds=" + courseIds + '}'; }


}