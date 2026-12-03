package com.alex.unijourneybackend.modules.student.domain.model;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.StudyPlanId;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;

public final class StudyPlan {

    public static final int ORDERING_MAX_LENGTH = 255;
    private static final String COURSE_ID_NOT_NULL = "courseId must not be null";

    private final StudyPlanId id;
    private String ordering;
    private final Set<CourseId> courseIds;
    /** Year in this plan of the courses swapped in from another slot (see {@link #replaceCourse}). */
    private final Map<CourseId, Integer> placements;

    // Creazione
    public StudyPlan(String ordering, Set<CourseId> courseIds) {
        this.id = StudyPlanId.newId();
        this.ordering = validateOrdering(ordering);
        this.courseIds = new HashSet<>(Objects.requireNonNull(courseIds, "courseIds must not be null"));
        this.placements = new HashMap<>();
    }

    private StudyPlan(StudyPlanId id, String ordering, Set<CourseId> courseIds, Map<CourseId, Integer> placements) {
        this.id = id;
        this.ordering = ordering;
        this.courseIds = new HashSet<>(courseIds);
        this.placements = new HashMap<>(placements);
        this.placements.keySet().retainAll(this.courseIds);
    }

    // Ricostruzione dalla persistenza
    public static StudyPlan restore(StudyPlanId id, String ordering, Set<CourseId> courseIds) {
        return new StudyPlan(id, ordering, courseIds, Map.of());
    }

    public static StudyPlan restore(StudyPlanId id, String ordering, Set<CourseId> courseIds, Map<CourseId, Integer> placements) {
        return new StudyPlan(id, ordering, courseIds, Objects.requireNonNull(placements, "placements must not be null"));
    }

    public StudyPlanId getId() { return id; }
    public String getOrdering() { return ordering; }
    public Set<CourseId> getCourseIds() { return Collections.unmodifiableSet(courseIds); }
    public Map<CourseId, Integer> getPlacements() { return Collections.unmodifiableMap(placements); }

    /** Year the course has in this plan, when it differs from its own year of study (swapped in). */
    public Optional<Integer> placementOf(CourseId courseId) {
        return Optional.ofNullable(placements.get(Objects.requireNonNull(courseId, COURSE_ID_NOT_NULL)));
    }

    /**
     * Swaps a course for another: the new one takes the slot, i.e. the year of study, of the old one.
     * @param yearOfStudy year of the replaced course in this plan
     */
    public void replaceCourse(CourseId toRemove, CourseId toAdd, int yearOfStudy) {
        Guard.isTrue(yearOfStudy >= 1, "yearOfStudy must be positive");
        removeCourse(toRemove);
        addCourse(toAdd);
        placements.put(toAdd, yearOfStudy);
    }

    public void changeOrdering(String ordering) { this.ordering = validateOrdering(ordering); }

    /** Starts the plan over: new ordering and courses, no swapped-in placements. */
    public void reset(String ordering, Set<CourseId> courseIds) {
        Objects.requireNonNull(courseIds, "courseIds must not be null");
        this.ordering = validateOrdering(ordering);
        this.courseIds.clear();
        this.courseIds.addAll(courseIds);
        this.placements.clear();
    }


    public void addCourse(CourseId courseId) {
        Objects.requireNonNull(courseId, COURSE_ID_NOT_NULL);
        if (!courseIds.add(courseId))
            throw new DomainValidationException("Course already present in study plan: " + courseId);
    }

    public void removeCourse(CourseId courseId) {
        Objects.requireNonNull(courseId, COURSE_ID_NOT_NULL);
        if (!courseIds.remove(courseId))
            throw new DomainValidationException("Course not found in study plan: " + courseId);
        placements.remove(courseId);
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