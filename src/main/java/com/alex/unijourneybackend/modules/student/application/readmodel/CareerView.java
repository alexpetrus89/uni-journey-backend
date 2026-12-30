package com.alex.unijourneybackend.modules.student.application.readmodel;

import java.time.LocalDate;

/**
 * A student career: degree course, register, state and progress (CFU registered in the booklet
 * out of the CFU of the study plan; null in lists). The graduation fields are null until
 * the degree, {@code transferredOn} unless the student left for another degree course.
 *
 * @param current the career the account works with (study plan, booklet, appeals)
 */
public record CareerView(
    String careerId,
    String register,
    StudentView.DegreeCourse degreeCourse,
    String status,
    boolean current,
    LocalDate enrolledOn,
    LocalDate graduatedOn,
    LocalDate transferredOn,
    Integer finalGrade,
    boolean finalHonors,
    Integer earnedCfu,
    Integer totalCfu
) {}
