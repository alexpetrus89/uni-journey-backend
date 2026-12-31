package com.alex.unijourneybackend.modules.credit_recognition.application.readmodel;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A file in front of the professor. Once evaluated only the answer matters: exams and plan are empty.
 *
 * @param exams those passed in the other masters
 * @param plan  the courses still to pass, each with the exams proposed for it
 */
public record CreditSheet(CreditsToEvaluate file, List<Exam> exams, List<PlannedCourse> plan, boolean mayRecognize, boolean mayReject) {

    public CreditSheet {
        exams = List.copyOf(exams);
        plan = List.copyOf(plan);
    }

    /** @param degreeCourse where it was passed */
    public record Exam(
        UUID id, String name, String degreeCourse, String subject, int cfu, int grade, boolean honors, LocalDate date
    ) {}

    /** @param elective one the student could choose for a place still empty: recognised, it fills it */
    public record PlannedCourse(UUID id, String name, String subject, int cfu, int yearOfStudy, boolean elective, Set<UUID> proposed) {}
}
