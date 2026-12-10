package com.alex.unijourneybackend.modules.student.application.readmodel;

import java.time.LocalDate;

/**
 * A student career: degree course, register, state and progress (CFU registered in the booklet
 * out of the CFU of the study plan; null in lists). Graduation fields are null while the career
 * is active.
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
    Integer finalGrade,
    boolean finalHonors,
    Integer earnedCfu,
    Integer totalCfu
) {}
