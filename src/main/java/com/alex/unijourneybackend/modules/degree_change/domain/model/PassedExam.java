package com.alex.unijourneybackend.modules.degree_change.domain.model;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;

/** An exam of the career to leave: the booklet's entry, with the subject and the CFU of its course. */
public record PassedExam(UUID id, String name, CourseType subject, int cfu, int grade, boolean honors, LocalDate date) {

    public PassedExam {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(date, "date must not be null");
    }
}
