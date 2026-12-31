package com.alex.unijourneybackend.modules.credit_recognition.domain.model;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/**
 * An exam of another career: the booklet's entry, with the subject and the CFU of its course.
 *
 * @param register the career it was passed in
 */
public record PassedExam(
    UUID id, CourseId course, Register register, String name, CourseType subject, int cfu, int grade, boolean honors, LocalDate date
) {

    public PassedExam {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(course, "course must not be null");
        Objects.requireNonNull(register, "register must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(date, "date must not be null");
    }
}
