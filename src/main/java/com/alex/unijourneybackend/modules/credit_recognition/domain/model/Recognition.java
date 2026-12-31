package com.alex.unijourneybackend.modules.credit_recognition.domain.model;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;

/** The professor's decision for one course of the new plan: it counts as passed thanks to these {@link PassedExam}s, exams or modules. */
public record Recognition(CourseId course, Set<UUID> exams) {

    public Recognition {
        Objects.requireNonNull(course, "course must not be null");
        exams = Set.copyOf(exams);
        Guard.isTrue(!exams.isEmpty(), "A recognised course needs at least one exam");
    }
}
