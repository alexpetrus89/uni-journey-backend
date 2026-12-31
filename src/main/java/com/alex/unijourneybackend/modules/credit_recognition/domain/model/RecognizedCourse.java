package com.alex.unijourneybackend.modules.credit_recognition.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;

/**
 * A course of the new plan with the grade it takes: that of the exam it comes from or, from several, their mean weighted by CFU
 * and rounded half up, as for the modules of an integrated course. Honours only if every exam has them.
 */
public record RecognizedCourse(CourseId course, String name, int cfu, List<PassedExam> exams) {

    public RecognizedCourse {
        Objects.requireNonNull(course, "course must not be null");
        exams = exams.stream().sorted(Comparator.comparing(PassedExam::date).thenComparing(PassedExam::name)).toList();
        Guard.isTrue(!exams.isEmpty(), "A recognised course needs at least one exam");
    }

    public int grade() {
        int weighted = exams.stream().mapToInt(exam -> exam.grade() * exam.cfu()).sum();
        return BigDecimal.valueOf(weighted).divide(BigDecimal.valueOf(examCfu()), 0, RoundingMode.HALF_UP).intValue();
    }

    public boolean honors() {
        return exams.stream().allMatch(PassedExam::honors);
    }

    /** The day of the last exam. */
    public LocalDate date() {
        return exams.getLast().date();
    }

    public int examCfu() {
        return exams.stream().mapToInt(PassedExam::cfu).sum();
    }

    /** Where it comes from: an integrated exam is named once when all its modules are here. */
    public List<String> origins() {
        return exams.stream().map(exam -> isWhole(exam) ? exam.name() : exam.label()).distinct().toList();
    }

    private boolean isWhole(PassedExam exam) {
        return exam.module() == null
            || exams.stream().filter(other -> other.examination().equals(exam.examination())).count() == exam.module().count();
    }
}
