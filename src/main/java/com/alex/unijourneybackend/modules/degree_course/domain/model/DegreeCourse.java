package com.alex.unijourneybackend.modules.degree_course.domain.model;

import java.util.Objects;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

public final class DegreeCourse {

    public static final int NAME_MAX_LENGTH = 100;

    private final DegreeCourseId id;
    private String name;
    private DegreeType graduationClass;
    private int duration;

    // Creazione
    public DegreeCourse(String name, DegreeType graduationClass, int duration) {
        this.id = DegreeCourseId.newId();
        this.name = validateName(name);
        this.graduationClass = Objects.requireNonNull(graduationClass, "graduationClass must not be null");
        this.duration = validateDuration(duration);
    }

    private DegreeCourse(DegreeCourseId id, String name, DegreeType graduationClass, int duration) {
        this.id = id;
        this.name = name;
        this.graduationClass = graduationClass;
        this.duration = duration;
    }

    // Ricostruzione dalla persistenza
    public static DegreeCourse restore(DegreeCourseId id, String name, DegreeType graduationClass, int duration) {
        return new DegreeCourse(id, name, graduationClass, duration);
    }

    public DegreeCourseId getId() { return id; }
    public String getName() { return name; }
    public DegreeType getGraduationClass() { return graduationClass; }
    public int getDuration() { return duration; }

    public void changeName(String name) { this.name = validateName(name); }
    public void changeGraduationClass(DegreeType graduationClass) {
        this.graduationClass = Objects.requireNonNull(graduationClass, "graduationClass must not be null");
    }
    public void changeDuration(int duration) { this.duration = validateDuration(duration); }

    private static String validateName(String name) {
        Guard.hasText(name, "name must not be blank");
        String trimmed = name.trim();
        Guard.isTrue(trimmed.length() <= NAME_MAX_LENGTH, "name must be at most " + NAME_MAX_LENGTH + " characters");
        return trimmed;
    }

    private static int validateDuration(int duration) {
        Guard.isTrue(duration > 0, "duration must be positive");
        return duration;
    }

    @Override public boolean equals(Object o) { return this == o || (o instanceof DegreeCourse dc && id.equals(dc.id)); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() {
        return "DegreeCourse{id=" + id + ", name='" + name + "', graduationClass=" + graduationClass + ", duration=" + duration + '}';
    }


}