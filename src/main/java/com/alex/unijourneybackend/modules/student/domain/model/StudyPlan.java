package com.alex.unijourneybackend.modules.student.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.StudyPlanId;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;

public final class StudyPlan {

    public static final int ORDERING_MAX_LENGTH = 255;
    private static final String COURSE_ID_NOT_NULL = "courseId must not be null";

    private final StudyPlanId id;
    private String ordering;
    private final Set<CourseId> courseIds;
    /** Year in this plan of the courses swapped in from another slot (see {@link #replaceCourse}). */
    private final Map<CourseId, Integer> placements;
    /** Name of the curriculum the plan was copied from, null for a plan made without one. */
    private String curriculum;
    /** The places the curriculum leaves to the student, in its order. */
    private final List<PlanSlot> slots;

    // Creazione
    public StudyPlan(String ordering, Set<CourseId> courseIds) {
        this.id = StudyPlanId.newId();
        this.ordering = validateOrdering(ordering);
        this.courseIds = new HashSet<>(Objects.requireNonNull(courseIds, "courseIds must not be null"));
        this.placements = new HashMap<>();
        this.slots = new ArrayList<>();
    }

    /** The plan of a new student of the curriculum: its courses, and its slots still empty. */
    public static StudyPlan of(String ordering, Curriculum curriculum) {
        Map<CourseId, Integer> placements = new HashMap<>();
        curriculum.courses().stream()
            .filter(course -> course.yearOfStudy() != null)
            .forEach(course -> placements.put(course.courseId(), course.yearOfStudy()));
        return new StudyPlan(
            StudyPlanId.newId(),
            validateOrdering(ordering),
            curriculum.courses().stream().map(course -> course.courseId()).collect(Collectors.toSet()),
            placements,
            curriculum.name(),
            curriculum.slots().stream()
                .map(slot -> PlanSlot.empty(slot.yearOfStudy(), slot.semester(), slot.cfu(), slot.options()))
                .toList());
    }

    private StudyPlan(StudyPlanId id, String ordering, Set<CourseId> courseIds, Map<CourseId, Integer> placements,
        String curriculum, List<PlanSlot> slots) {
        this.id = id;
        this.ordering = ordering;
        this.courseIds = new HashSet<>(courseIds);
        this.placements = new HashMap<>(placements);
        this.placements.keySet().retainAll(this.courseIds);
        this.curriculum = curriculum;
        this.slots = new ArrayList<>(slots);
    }

    // Ricostruzione dalla persistenza
    public static StudyPlan restore(StudyPlanId id, String ordering, Set<CourseId> courseIds) {
        return new StudyPlan(id, ordering, courseIds, Map.of(), null, List.of());
    }

    public static StudyPlan restore(StudyPlanId id, String ordering, Set<CourseId> courseIds, Map<CourseId, Integer> placements) {
        return new StudyPlan(id, ordering, courseIds, Objects.requireNonNull(placements, "placements must not be null"), null, List.of());
    }

    public static StudyPlan restore(
        StudyPlanId id,
        String ordering,
        Set<CourseId> courseIds,
        Map<CourseId, Integer> placements,
        String curriculum,
        List<PlanSlot> slots
    ) {
        return new StudyPlan(id, ordering, courseIds, placements, curriculum, slots);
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

    /** Starts the plan over: ordering, courses and curriculum of a fresh plan. */
    public void startOver(StudyPlan fresh) {
        Objects.requireNonNull(fresh, "fresh must not be null");
        this.ordering = fresh.ordering;
        this.courseIds.clear();
        this.courseIds.addAll(fresh.courseIds);
        this.placements.clear();
        this.placements.putAll(fresh.placements);
        this.curriculum = fresh.curriculum;
        this.slots.clear();
        this.slots.addAll(fresh.slots);
    }

    // ----- curriculum and its slots
    public Optional<String> getCurriculum() { return Optional.ofNullable(curriculum); }
    public List<PlanSlot> getSlots() { return Collections.unmodifiableList(slots); }

    /** The student has made every choice the curriculum leaves. */
    public boolean isComplete() { return slots.stream().noneMatch(slot -> slot.isEmpty()); }

    /** CFU of the choices still to make: with those of the courses, the CFU of the whole plan. */
    public int openCfu() { return slots.stream().filter(slot -> slot.isEmpty()).mapToInt(slot -> slot.cfu()).sum(); }

    public Optional<PlanSlot> findSlot(UUID slotId) {
        return slots.stream().filter(slot -> slot.id().equals(slotId)).findFirst();
    }

    /**
     * Fills a slot, or changes the course in it. The course takes the year of the slot.
     *
     * @return the course that was in the slot, now out of the plan
     */
    public Optional<CourseId> choose(UUID slotId, CourseId course, int cfu) {
        Objects.requireNonNull(course, COURSE_ID_NOT_NULL);
        PlanSlot slot = findSlot(slotId).orElseThrow(() -> new NoSuchElementException("Slot not found in study plan: " + slotId));
        if (courseIds.contains(course))
            throw new StateConflictException("The course is already in the study plan.");
        if (!slot.accepts(course, cfu))
            throw new StateConflictException("The course cannot fill this place of the study plan: other CFU, or not among its options.");
        Optional<CourseId> previous = slot.chosenCourse();
        previous.ifPresent(this::removeCourse);
        addCourse(course);
        placements.put(course, slot.yearOfStudy());
        slots.set(slots.indexOf(findSlot(slotId).orElseThrow()), slot.filledWith(course));
        return previous;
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
        slots.replaceAll(slot -> courseId.equals(slot.chosen()) ? slot.filledWith(null) : slot);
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