package com.alex.unijourneybackend.modules.curriculum.domain.model;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.PlannedCourse;

/** The courses and the slots of a draft: unlike a {@link Curriculum} it may break the rules, which CurriculumRules lists. */
public record Composition(List<PlannedCourse> courses, List<ElectiveSlot> slots) {

    public static final Composition EMPTY = new Composition(List.of(), List.of());

    public Composition {
        courses = List.copyOf(courses);
        slots = List.copyOf(slots);
        Set<CourseId> seen = new HashSet<>();
        for (PlannedCourse course : courses) Guard.isTrue(seen.add(course.courseId()), "A curriculum cannot hold the same course twice");
    }

    public static Composition of(Curriculum curriculum) {
        return new Composition(curriculum.courses(), curriculum.slots());
    }

    /** The courses every student takes. */
    public Set<CourseId> courseIds() {
        return courses.stream().map(PlannedCourse::courseId).collect(Collectors.toUnmodifiableSet());
    }

    /** Those and the ones of the groups to choose from. */
    public Set<CourseId> allCourseIds() {
        Set<CourseId> all = new HashSet<>(courseIds());
        slots.forEach(slot -> all.addAll(slot.options()));
        return Set.copyOf(all);
    }
}
