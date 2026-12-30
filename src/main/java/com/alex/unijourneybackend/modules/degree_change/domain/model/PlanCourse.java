package com.alex.unijourneybackend.modules.degree_change.domain.model;

import java.util.Objects;

import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;

/** A course of the study plan the student would move to, in the year it has there. */
public record PlanCourse(CourseId id, String name, CourseType subject, int cfu, int yearOfStudy) {

    public PlanCourse {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
    }
}
