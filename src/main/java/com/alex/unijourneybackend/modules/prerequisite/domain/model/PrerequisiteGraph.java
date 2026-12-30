package com.alex.unijourneybackend.modules.prerequisite.domain.model;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.prerequisite.domain.exception.PrerequisiteNotAllowedException;

/**
 * The prerequisites of one degree course: a directed graph with an edge from each course to those whose exam comes
 * before. It must stay <em>acyclic</em>, because in a cycle every exam waits for another one and nobody could
 * ever take any of them: an acyclic graph always has a topological order, that is an order in which the exams can
 * be taken. No single edge can tell, so the whole graph is the aggregate.
 */
public final class PrerequisiteGraph {

    private final Map<CourseId, Course> courses;
    private final Map<CourseId, Set<CourseId>> prerequisites = new HashMap<>();

    /** @param courses all the courses of the degree course */
    public PrerequisiteGraph(Collection<Course> courses, Map<CourseId, Set<CourseId>> prerequisites) {
        this.courses = new LinkedHashMap<>();
        courses.forEach(course -> this.courses.put(course.getId(), course));
        prerequisites.forEach((course, before) -> this.prerequisites.put(course, new HashSet<>(before)));
    }

    public Collection<Course> courses() { return List.copyOf(courses.values()); }

    /** The direct prerequisites of a course, in the order they are taught. */
    public List<Course> prerequisitesOf(CourseId course) {
        return prerequisites.getOrDefault(course, Set.of()).stream().map(this::require).sorted(TAUGHT).toList();
    }

    /** The courses that could be added to the prerequisites of this one. */
    public List<Course> candidatesFor(CourseId courseId) {
        Course course = require(courseId);
        Set<CourseId> already = prerequisites.getOrDefault(courseId, Set.of());
        return courses.values().stream()
            .filter(candidate -> !already.contains(candidate.getId()))
            .filter(candidate -> objection(course, candidate).isEmpty())
            .sorted(TAUGHT)
            .toList();
    }

    /**
     * @return false when it was already there
     * @throws NoSuchElementException          if one of the two is not a course of this degree course
     * @throws PrerequisiteNotAllowedException if the exam could then never be taken, or only later than it should
     */
    public boolean add(CourseId courseId, CourseId prerequisiteId) {
        Course course = require(courseId);
        Course prerequisite = require(prerequisiteId);
        if (prerequisites.getOrDefault(courseId, Set.of()).contains(prerequisiteId)) return false;
        objection(course, prerequisite).ifPresent(reason -> { throw new PrerequisiteNotAllowedException(reason); });
        return prerequisites.computeIfAbsent(courseId, id -> new HashSet<>()).add(prerequisiteId);
    }

    private Optional<String> objection(Course course, Course prerequisite) {
        if (course.equals(prerequisite)) return Optional.of("A course cannot be a prerequisite of itself.");
        if (PERIOD.compare(prerequisite, course) > 0)
            return Optional.of("'%s' is taught after '%s'.".formatted(prerequisite.getName(), course.getName()));
        if (comesBefore(course.getId(), prerequisite.getId()))
            return Optional.of("'%s' already needs '%s': neither exam could ever be taken.".formatted(prerequisite.getName(), course.getName()));
        return Optional.empty();
    }

    /** Whether {@code first} must be passed before {@code second}, directly or through other courses. */
    private boolean comesBefore(CourseId first, CourseId second) {
        Set<CourseId> visited = new HashSet<>();
        Deque<CourseId> toVisit = new ArrayDeque<>(List.of(second));
        while (!toVisit.isEmpty())
            for (CourseId before : prerequisites.getOrDefault(toVisit.pop(), Set.of())) {
                if (before.equals(first)) return true;
                if (visited.add(before)) toVisit.push(before);
            }
        return false;
    }

    private Course require(CourseId id) {
        Course course = courses.get(id);
        if (course == null) throw new NoSuchElementException("Course '%s' is not in this degree course.".formatted(id));
        return course;
    }

    /** When the lectures of the whole course end: an integrated one lasts until its last module. */
    private static final Comparator<Course> PERIOD = Comparator.<Course>comparingInt(Course::getYearOfStudy)
        .thenComparingInt(Course::lastSemester);
    private static final Comparator<Course> TAUGHT = PERIOD.thenComparing(Course::getName);
}
