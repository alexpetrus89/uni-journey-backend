package com.alex.unijourneybackend.modules.degree_change.application.readmodel;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A request in front of the professor. Once evaluated only the answer matters: exams and plan are empty.
 *
 * @param exams           those passed in the career to leave that can be recognised
 * @param plan            the courses of the study plan asked for, each with the exams proposed for it
 * @param lastYear        the latest year of course the new career may start from
 * @param entryThresholds year of course -> recognised CFU that suggest it
 */
public record EvaluationSheet(
    RequestToEvaluate request,
    List<Exam> exams,
    List<Course> plan,
    int lastYear,
    Map<Integer, Integer> entryThresholds,
    boolean mayAccept,
    boolean mayReject
) {

    public EvaluationSheet {
        exams = List.copyOf(exams);
        plan = List.copyOf(plan);
        entryThresholds = Map.copyOf(entryThresholds);
    }

    public record Exam(UUID id, String name, String subject, int cfu, int grade, boolean honors, LocalDate date) {}

    public record Course(UUID id, String name, String subject, int cfu, int yearOfStudy, Set<UUID> proposed) {}
}
