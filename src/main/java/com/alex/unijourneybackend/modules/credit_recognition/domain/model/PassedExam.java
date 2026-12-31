package com.alex.unijourneybackend.modules.credit_recognition.domain.model;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/**
 * What a student passed in another career and can count in this one: a booklet entry or, for an integrated course, one of its modules,
 * each with its own grade and CFU. The subject is that of the course.
 *
 * @param id          what the professor chooses: the booklet entry, or the module's result
 * @param examination the booklet entry
 * @param register    the career it was passed in
 * @param name        the course's name
 * @param module      null when it is the whole exam
 */
public record PassedExam(
    UUID id, UUID examination, CourseId course, Register register, String name, Module module, CourseType subject, int cfu, int grade,
    boolean honors, LocalDate date
) {

    /** A module of an integrated course: the {@code position}-th of {@code count}. */
    public record Module(String name, int position, int count) {

        public Module {
            Objects.requireNonNull(name, "name must not be null");
        }
    }

    public PassedExam {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(examination, "examination must not be null");
        Objects.requireNonNull(course, "course must not be null");
        Objects.requireNonNull(register, "register must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(date, "date must not be null");
    }

    /** "analisi matematica (analisi 1)". */
    public String label() {
        return module == null ? name : "%s (%s)".formatted(name, module.name());
    }

    /** By name, the modules of a course in their order. */
    public static Comparator<PassedExam> byName() {
        return Comparator.comparing(PassedExam::name).thenComparing(PassedExam::date, Comparator.reverseOrder())
            .thenComparing(PassedExam::examination).thenComparingInt(exam -> exam.module() == null ? 0 : exam.module().position());
    }
}
